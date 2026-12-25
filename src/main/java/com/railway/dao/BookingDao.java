package com.railway.dao;

import com.railway.db.SqlErrors;
import com.railway.model.Booking;
import com.railway.model.BookingJourney;
import com.railway.model.BookingListItem;
import com.railway.model.JourneySegment;
import com.railway.model.Station;
import com.railway.model.enums.BookingStatus;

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

/** SQL for the Bookings table. */
public class BookingDao {

    private static final String PNR_CONSTRAINT = "UQ_Bookings_PNR";

    private static final String JOURNEY_QUERY = """
            SELECT b.BookingId, b.PNR, b.UserId, b.ScheduleId, b.TravelClassId, b.SourceStationId,
                   b.DestinationStationId, b.JourneyDate, b.BookingDate, b.TotalFare, b.Status,
                   t.TrainNumber, t.TrainName, tc.ClassCode, sch.OriginDepartureDate,
                   src.StationId AS SrcId, src.StationCode AS SrcCode, src.StationName AS SrcName,
                   src.City AS SrcCity, src.State AS SrcState, src.IsActive AS SrcActive,
                   dst.StationId AS DstId, dst.StationCode AS DstCode, dst.StationName AS DstName,
                   dst.City AS DstCity, dst.State AS DstState, dst.IsActive AS DstActive,
                   rs.StopSequence AS SrcSeq, rs.DepartureTime AS SrcDeparture, rs.DayOffset AS SrcDayOffset,
                   rd.StopSequence AS DstSeq, rd.ArrivalTime AS DstArrival, rd.DayOffset AS DstDayOffset
            FROM Bookings b
            JOIN TrainSchedules sch ON sch.ScheduleId = b.ScheduleId
            JOIN Trains t ON t.TrainId = sch.TrainId
            JOIN TravelClasses tc ON tc.TravelClassId = b.TravelClassId
            JOIN Stations src ON src.StationId = b.SourceStationId
            JOIN Stations dst ON dst.StationId = b.DestinationStationId
            JOIN TrainRoutes rs ON rs.TrainId = t.TrainId AND rs.StationId = b.SourceStationId
            JOIN TrainRoutes rd ON rd.TrainId = t.TrainId AND rd.StationId = b.DestinationStationId
            """;

    /**
     * Inserts the booking and returns its id. Returns empty if the PNR collides
     * with an existing one, so the caller can generate a new PNR and retry.
     */
    public Optional<Integer> insert(Connection connection, Booking booking) throws SQLException {
        String sql = """
                INSERT INTO Bookings (PNR, UserId, ScheduleId, TravelClassId, SourceStationId,
                                      DestinationStationId, JourneyDate, TotalFare, Status)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)""";
        try (PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, booking.pnr());
            ps.setInt(2, booking.userId());
            ps.setInt(3, booking.scheduleId());
            ps.setInt(4, booking.travelClassId());
            ps.setInt(5, booking.sourceStationId());
            ps.setInt(6, booking.destinationStationId());
            ps.setDate(7, Date.valueOf(booking.journeyDate()));
            ps.setBigDecimal(8, booking.totalFare());
            ps.setString(9, booking.status().name());
            ps.executeUpdate();
            return Optional.of(JdbcValues.generatedKey(ps));
        } catch (SQLException e) {
            if (SqlErrors.isUniqueViolation(e, PNR_CONSTRAINT)) {
                return Optional.empty();
            }
            throw e;
        }
    }

    public void updateStatus(Connection connection, int bookingId, BookingStatus status) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("UPDATE Bookings SET Status = ? WHERE BookingId = ?")) {
            ps.setString(1, status.name());
            ps.setInt(2, bookingId);
            ps.executeUpdate();
        }
    }

    public Optional<BookingJourney> findJourneyByPnr(Connection connection, String pnr) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(JOURNEY_QUERY + "WHERE b.PNR = ?")) {
            ps.setString(1, pnr);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapJourney(rs)) : Optional.empty();
            }
        }
    }

    public Optional<BookingJourney> findJourneyById(Connection connection, int bookingId) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(JOURNEY_QUERY + "WHERE b.BookingId = ?")) {
            ps.setInt(1, bookingId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapJourney(rs)) : Optional.empty();
            }
        }
    }

    public List<BookingJourney> findJourneysByUser(Connection connection, int userId) throws SQLException {
        List<BookingJourney> journeys = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(JOURNEY_QUERY + "WHERE b.UserId = ? ORDER BY b.BookingDate DESC")) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    journeys.add(mapJourney(rs));
                }
            }
        }
        return journeys;
    }

    public List<BookingListItem> findListBySchedule(Connection connection, int scheduleId) throws SQLException {
        String sql = """
                SELECT b.PNR, u.LoginId, tc.ClassCode, src.StationCode AS SrcCode, dst.StationCode AS DstCode,
                       (SELECT COUNT(*) FROM BookingPassengers bp WHERE bp.BookingId = b.BookingId) AS Travellers,
                       b.TotalFare, b.Status, b.BookingDate
                FROM Bookings b
                JOIN Users u ON u.UserId = b.UserId
                JOIN TravelClasses tc ON tc.TravelClassId = b.TravelClassId
                JOIN Stations src ON src.StationId = b.SourceStationId
                JOIN Stations dst ON dst.StationId = b.DestinationStationId
                WHERE b.ScheduleId = ?
                ORDER BY b.BookingDate""";
        List<BookingListItem> items = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, scheduleId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    items.add(new BookingListItem(rs.getString("PNR"), rs.getString("LoginId"),
                            rs.getString("ClassCode"), rs.getString("SrcCode"), rs.getString("DstCode"),
                            rs.getInt("Travellers"), rs.getBigDecimal("TotalFare"),
                            BookingStatus.valueOf(rs.getString("Status")), JdbcValues.dateTime(rs, "BookingDate")));
                }
            }
        }
        return items;
    }

    /** True if any booking (even cancelled) exists for the train; its route is then frozen. */
    public boolean existsForTrain(Connection connection, int trainId) throws SQLException {
        String sql = """
                SELECT COUNT(*) FROM Bookings b
                JOIN TrainSchedules s ON s.ScheduleId = b.ScheduleId
                WHERE s.TrainId = ?""";
        return countIsPositive(connection, sql, trainId);
    }

    /** True if the run still has bookings that are not fully cancelled. */
    public boolean existsActiveForSchedule(Connection connection, int scheduleId) throws SQLException {
        String sql = "SELECT COUNT(*) FROM Bookings WHERE ScheduleId = ? AND Status <> 'CANCELLED'";
        return countIsPositive(connection, sql, scheduleId);
    }

    private boolean countIsPositive(Connection connection, String sql, int id) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1) > 0;
            }
        }
    }

    private BookingJourney mapJourney(ResultSet rs) throws SQLException {
        LocalDate originDate = rs.getDate("OriginDepartureDate").toLocalDate();
        LocalDateTime departure = LocalDateTime.of(originDate.plusDays(rs.getInt("SrcDayOffset")),
                rs.getTime("SrcDeparture").toLocalTime());
        LocalDateTime arrival = LocalDateTime.of(originDate.plusDays(rs.getInt("DstDayOffset")),
                rs.getTime("DstArrival").toLocalTime());
        return new BookingJourney(
                mapBooking(rs),
                rs.getString("TrainNumber"),
                rs.getString("TrainName"),
                rs.getString("ClassCode"),
                mapStation(rs, "Src"),
                mapStation(rs, "Dst"),
                new JourneySegment(rs.getInt("SrcSeq"), rs.getInt("DstSeq")),
                departure,
                arrival);
    }

    private Booking mapBooking(ResultSet rs) throws SQLException {
        return new Booking(
                rs.getInt("BookingId"),
                rs.getString("PNR"),
                rs.getInt("UserId"),
                rs.getInt("ScheduleId"),
                rs.getInt("TravelClassId"),
                rs.getInt("SourceStationId"),
                rs.getInt("DestinationStationId"),
                rs.getDate("JourneyDate").toLocalDate(),
                JdbcValues.dateTime(rs, "BookingDate"),
                rs.getBigDecimal("TotalFare"),
                BookingStatus.valueOf(rs.getString("Status")));
    }

    private Station mapStation(ResultSet rs, String prefix) throws SQLException {
        return new Station(
                rs.getInt(prefix + "Id"),
                rs.getString(prefix + "Code"),
                rs.getString(prefix + "Name"),
                rs.getString(prefix + "City"),
                rs.getString(prefix + "State"),
                rs.getBoolean(prefix + "Active"));
    }
}
