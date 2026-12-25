package com.railway.dao;

import com.railway.model.ScheduleSummary;
import com.railway.model.TrainSchedule;
import com.railway.model.enums.ScheduleStatus;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** SQL for the TrainSchedules table. */
public class ScheduleDao {

    private static final String SELECT_COLUMNS =
            "SELECT ScheduleId, TrainId, OriginDepartureDate, Status, IsActive FROM TrainSchedules ";

    private static final String SUMMARY_QUERY = """
            SELECT s.ScheduleId, t.TrainNumber, t.TrainName, s.OriginDepartureDate, s.Status,
                   (SELECT COUNT(*) FROM BookingPassengers bp
                    JOIN Bookings b ON b.BookingId = bp.BookingId
                    WHERE b.ScheduleId = s.ScheduleId AND bp.Status <> 'CANCELLED') AS ActiveTravellers
            FROM TrainSchedules s
            JOIN Trains t ON t.TrainId = s.TrainId
            """;

    public int insert(Connection connection, int trainId, LocalDate originDepartureDate) throws SQLException {
        String sql = "INSERT INTO TrainSchedules (TrainId, OriginDepartureDate) VALUES (?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, trainId);
            ps.setDate(2, Date.valueOf(originDepartureDate));
            ps.executeUpdate();
            return JdbcValues.generatedKey(ps);
        }
    }

    public Optional<TrainSchedule> findById(Connection connection, int scheduleId) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(SELECT_COLUMNS + "WHERE ScheduleId = ?")) {
            ps.setInt(1, scheduleId);
            return findOne(ps);
        }
    }

    public Optional<TrainSchedule> findByTrainAndDate(Connection connection, int trainId, LocalDate date) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(SELECT_COLUMNS + "WHERE TrainId = ? AND OriginDepartureDate = ?")) {
            ps.setInt(1, trainId);
            ps.setDate(2, Date.valueOf(date));
            return findOne(ps);
        }
    }

    /**
     * Reads the schedule and keeps a shared lock on its row until the transaction ends.
     * Bookings and cancellations take this lock first, so Prepare Chart (which updates
     * the row) waits for them, and they cannot start while the chart is being prepared.
     */
    public Optional<TrainSchedule> findByIdHoldingSharedLock(Connection connection, int scheduleId) throws SQLException {
        String sql = "SELECT ScheduleId, TrainId, OriginDepartureDate, Status, IsActive "
                + "FROM TrainSchedules WITH (HOLDLOCK) WHERE ScheduleId = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, scheduleId);
            return findOne(ps);
        }
    }

    /** Reads the schedule with an update lock, used before changing its status. */
    public Optional<TrainSchedule> findByIdForUpdate(Connection connection, int scheduleId) throws SQLException {
        String sql = "SELECT ScheduleId, TrainId, OriginDepartureDate, Status, IsActive "
                + "FROM TrainSchedules WITH (UPDLOCK, HOLDLOCK) WHERE ScheduleId = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, scheduleId);
            return findOne(ps);
        }
    }

    public List<ScheduleSummary> findSummariesByTrain(Connection connection, int trainId) throws SQLException {
        String sql = SUMMARY_QUERY + "WHERE s.TrainId = ? AND s.IsActive = 1 ORDER BY s.OriginDepartureDate";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, trainId);
            return mapSummaries(ps);
        }
    }

    public List<ScheduleSummary> findSummariesFrom(Connection connection, LocalDate fromDate) throws SQLException {
        String sql = SUMMARY_QUERY + "WHERE s.OriginDepartureDate >= ? AND s.IsActive = 1 "
                + "ORDER BY s.OriginDepartureDate, t.TrainNumber";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(fromDate));
            return mapSummaries(ps);
        }
    }

    /** OPEN or CHART_PREPARED runs whose train has already left its origin station. */
    public List<Integer> findIdsDepartedBefore(Connection connection, LocalDateTime moment) throws SQLException {
        String sql = """
                SELECT s.ScheduleId
                FROM TrainSchedules s
                JOIN TrainRoutes r ON r.TrainId = s.TrainId AND r.StopSequence = 1
                WHERE s.Status IN ('OPEN', 'CHART_PREPARED')
                  AND DATEADD(SECOND, DATEDIFF(SECOND, CAST('00:00' AS TIME), r.DepartureTime),
                              CAST(s.OriginDepartureDate AS DATETIME2)) < ?""";
        List<Integer> ids = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            JdbcValues.setDateTime(ps, 1, moment);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ids.add(rs.getInt(1));
                }
            }
        }
        return ids;
    }

    public void updateStatus(Connection connection, int scheduleId, ScheduleStatus status) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("UPDATE TrainSchedules SET Status = ? WHERE ScheduleId = ?")) {
            ps.setString(1, status.name());
            ps.setInt(2, scheduleId);
            ps.executeUpdate();
        }
    }

    /** Soft delete: the run is hidden from searches but kept for history. */
    public void deactivate(Connection connection, int scheduleId) throws SQLException {
        String sql = "UPDATE TrainSchedules SET IsActive = 0, Status = 'CANCELLED' WHERE ScheduleId = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, scheduleId);
            ps.executeUpdate();
        }
    }

    private Optional<TrainSchedule> findOne(PreparedStatement ps) throws SQLException {
        try (ResultSet rs = ps.executeQuery()) {
            return rs.next() ? Optional.of(mapSchedule(rs)) : Optional.empty();
        }
    }

    private List<ScheduleSummary> mapSummaries(PreparedStatement ps) throws SQLException {
        List<ScheduleSummary> summaries = new ArrayList<>();
        try (ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                summaries.add(new ScheduleSummary(
                        rs.getInt("ScheduleId"),
                        rs.getString("TrainNumber"),
                        rs.getString("TrainName"),
                        rs.getDate("OriginDepartureDate").toLocalDate(),
                        ScheduleStatus.valueOf(rs.getString("Status")),
                        rs.getInt("ActiveTravellers")));
            }
        }
        return summaries;
    }

    private TrainSchedule mapSchedule(ResultSet rs) throws SQLException {
        return new TrainSchedule(
                rs.getInt("ScheduleId"),
                rs.getInt("TrainId"),
                rs.getDate("OriginDepartureDate").toLocalDate(),
                ScheduleStatus.valueOf(rs.getString("Status")),
                rs.getBoolean("IsActive"));
    }
}
