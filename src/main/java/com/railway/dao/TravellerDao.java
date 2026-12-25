package com.railway.dao;

import com.railway.model.JourneySegment;
import com.railway.model.Seat;
import com.railway.model.Traveller;
import com.railway.model.TravellerDetails;
import com.railway.model.WaitlistEntry;
import com.railway.model.enums.BerthType;
import com.railway.model.enums.Gender;
import com.railway.model.enums.PassengerStatus;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** SQL for the BookingPassengers table, which holds the travellers of each PNR. */
public class TravellerDao {

    /*
     * READPAST: waiting-list rows are only ever changed by the transaction holding the
     * waiting-list lock (see LockDao), so rows locked by other transactions can never be
     * waiting-list entries of this run and class. Skipping them, instead of waiting for
     * them, prevents a deadlock between the lock holder and bookings queued behind it.
     */
    private static final String WAITLIST_SCOPE = """
            FROM BookingPassengers bp WITH (READPAST)
            JOIN Bookings b WITH (READPAST) ON b.BookingId = bp.BookingId
            WHERE b.ScheduleId = ? AND b.TravelClassId = ? AND bp.Status = 'WAITLISTED'
            """;

    public int insertConfirmed(Connection connection, int bookingId, TravellerDetails details,
                               int seatId, BigDecimal fare) throws SQLException {
        return insert(connection, bookingId, details, PassengerStatus.CONFIRMED, fare,
                ps -> {
                    ps.setNull(6, Types.INTEGER);
                    ps.setInt(7, seatId);
                });
    }

    public int insertWaitlisted(Connection connection, int bookingId, TravellerDetails details,
                                int waitlistNumber, BigDecimal fare) throws SQLException {
        return insert(connection, bookingId, details, PassengerStatus.WAITLISTED, fare,
                ps -> {
                    ps.setInt(6, waitlistNumber);
                    ps.setNull(7, Types.INTEGER);
                });
    }

    public List<Traveller> findByBooking(Connection connection, int bookingId) throws SQLException {
        String sql = """
                SELECT bp.BookingPassengerId, bp.BookingId, bp.Name, bp.Age, bp.Gender, bp.Status,
                       bp.WaitlistNumber, bp.Fare, s.SeatId, s.TravelClassId, s.CoachNumber, s.SeatNumber, s.BerthType
                FROM BookingPassengers bp
                LEFT JOIN Seats s ON s.SeatId = bp.SeatId
                WHERE bp.BookingId = ?
                ORDER BY bp.BookingPassengerId""";
        List<Traveller> travellers = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, bookingId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    travellers.add(mapTraveller(rs));
                }
            }
        }
        return travellers;
    }

    /** Waiting-list travellers of one run and class, lowest WL number first. */
    public List<WaitlistEntry> findWaitlistInPriorityOrder(Connection connection, int scheduleId,
                                                           int travelClassId) throws SQLException {
        String sql = """
                SELECT bp.BookingPassengerId, bp.BookingId, b.PNR, bp.Name, bp.WaitlistNumber, bp.Fare,
                       rs.StopSequence AS FromStop, rd.StopSequence AS ToStop
                FROM BookingPassengers bp WITH (READPAST)
                JOIN Bookings b WITH (READPAST) ON b.BookingId = bp.BookingId
                JOIN TrainSchedules sch ON sch.ScheduleId = b.ScheduleId
                JOIN TrainRoutes rs ON rs.TrainId = sch.TrainId AND rs.StationId = b.SourceStationId
                JOIN TrainRoutes rd ON rd.TrainId = sch.TrainId AND rd.StationId = b.DestinationStationId
                WHERE b.ScheduleId = ? AND b.TravelClassId = ? AND bp.Status = 'WAITLISTED'
                ORDER BY bp.WaitlistNumber""";
        List<WaitlistEntry> entries = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, scheduleId);
            ps.setInt(2, travelClassId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    entries.add(new WaitlistEntry(rs.getInt("BookingPassengerId"), rs.getInt("BookingId"),
                            rs.getString("PNR"), rs.getString("Name"), rs.getInt("WaitlistNumber"),
                            new JourneySegment(rs.getInt("FromStop"), rs.getInt("ToStop")),
                            rs.getBigDecimal("Fare")));
                }
            }
        }
        return entries;
    }

    public int countWaitlisted(Connection connection, int scheduleId, int travelClassId) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("SELECT COUNT(*) " + WAITLIST_SCOPE)) {
            ps.setInt(1, scheduleId);
            ps.setInt(2, travelClassId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    public void confirm(Connection connection, int travellerId, int seatId) throws SQLException {
        String sql = """
                UPDATE BookingPassengers SET Status = 'CONFIRMED', SeatId = ?, WaitlistNumber = NULL
                WHERE BookingPassengerId = ?""";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, seatId);
            ps.setInt(2, travellerId);
            ps.executeUpdate();
        }
    }

    /** Marks the traveller cancelled. The seat id is kept for history; its reservations are deleted separately. */
    public void markCancelled(Connection connection, int travellerId, LocalDateTime cancelledAt) throws SQLException {
        String sql = """
                UPDATE BookingPassengers SET Status = 'CANCELLED', WaitlistNumber = NULL, CancelledAt = ?
                WHERE BookingPassengerId = ?""";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            JdbcValues.setDateTime(ps, 1, cancelledAt);
            ps.setInt(2, travellerId);
            ps.executeUpdate();
        }
    }

    /** Moves everyone behind a removed WL position one place forward. */
    public void closeWaitlistGap(Connection connection, int scheduleId, int travelClassId,
                                 int removedNumber) throws SQLException {
        String sql = """
                UPDATE bp SET bp.WaitlistNumber = bp.WaitlistNumber - 1
                """ + WAITLIST_SCOPE + "AND bp.WaitlistNumber > ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, scheduleId);
            ps.setInt(2, travelClassId);
            ps.setInt(3, removedNumber);
            ps.executeUpdate();
        }
    }

    private int insert(Connection connection, int bookingId, TravellerDetails details, PassengerStatus status,
                       BigDecimal fare, StatusColumnsBinder statusColumns) throws SQLException {
        String sql = """
                INSERT INTO BookingPassengers (BookingId, Name, Age, Gender, Status, WaitlistNumber, SeatId, Fare)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)""";
        try (PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, bookingId);
            ps.setString(2, details.name());
            ps.setInt(3, details.age());
            ps.setString(4, details.gender().name());
            ps.setString(5, status.name());
            statusColumns.bind(ps);
            ps.setBigDecimal(8, fare);
            ps.executeUpdate();
            return JdbcValues.generatedKey(ps);
        }
    }

    private Traveller mapTraveller(ResultSet rs) throws SQLException {
        PassengerStatus status = PassengerStatus.valueOf(rs.getString("Status"));
        Optional<Seat> seat = status == PassengerStatus.CONFIRMED ? Optional.of(mapSeat(rs)) : Optional.empty();
        return new Traveller(
                rs.getInt("BookingPassengerId"),
                rs.getInt("BookingId"),
                rs.getString("Name"),
                rs.getInt("Age"),
                Gender.fromCode(rs.getString("Gender")),
                status,
                JdbcValues.optionalInt(rs, "WaitlistNumber"),
                seat,
                rs.getBigDecimal("Fare"));
    }

    private Seat mapSeat(ResultSet rs) throws SQLException {
        return new Seat(rs.getInt("SeatId"), rs.getInt("TravelClassId"), rs.getString("CoachNumber"),
                rs.getInt("SeatNumber"), BerthType.valueOf(rs.getString("BerthType")));
    }

    @FunctionalInterface
    private interface StatusColumnsBinder {
        void bind(PreparedStatement ps) throws SQLException;
    }
}
