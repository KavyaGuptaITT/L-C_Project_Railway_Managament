package com.railway.dao;

import com.railway.db.SqlErrors;
import com.railway.exception.SeatAlreadyTakenException;
import com.railway.model.JourneySegment;
import com.railway.model.Seat;
import com.railway.model.enums.BerthType;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * SQL for the SeatReservations table: one row per seat per route hop.
 * The UNIQUE (ScheduleId, SeatId, HopSequence) constraint is what finally
 * prevents two travellers from holding the same seat on overlapping segments.
 */
public class SeatReservationDao {

    private static final String SEAT_HOP_CONSTRAINT = "UQ_SR_ScheduleSeatHop";

    /** Active seats of the class with no reservation on any hop of the segment, in coach/seat order. */
    public List<Seat> findFreeSeats(Connection connection, int scheduleId, int travelClassId,
                                    JourneySegment segment) throws SQLException {
        String sql = """
                SELECT s.SeatId, s.TravelClassId, s.CoachNumber, s.SeatNumber, s.BerthType
                FROM Seats s
                WHERE s.TravelClassId = ? AND s.IsActive = 1
                  AND NOT EXISTS (SELECT 1 FROM SeatReservations r
                                  WHERE r.ScheduleId = ? AND r.SeatId = s.SeatId
                                    AND r.HopSequence BETWEEN ? AND ?)
                ORDER BY s.CoachNumber, s.SeatNumber""";
        List<Seat> seats = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, travelClassId);
            ps.setInt(2, scheduleId);
            ps.setInt(3, segment.firstHop());
            ps.setInt(4, segment.lastHop());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    seats.add(new Seat(rs.getInt("SeatId"), rs.getInt("TravelClassId"), rs.getString("CoachNumber"),
                            rs.getInt("SeatNumber"), BerthType.valueOf(rs.getString("BerthType"))));
                }
            }
        }
        return seats;
    }

    /**
     * Reserves every hop of the segment on the seat in one statement, so either all
     * hops are inserted or none are.
     *
     * @throws SeatAlreadyTakenException if another traveller already holds any of the hops
     */
    public void reserve(Connection connection, int scheduleId, int seatId, JourneySegment segment,
                        int travellerId) throws SQLException {
        String rowPlaceholders = String.join(", ", Collections.nCopies(segment.hopCount(), "(?, ?, ?, ?)"));
        String sql = "INSERT INTO SeatReservations (ScheduleId, SeatId, HopSequence, BookingPassengerId) VALUES "
                + rowPlaceholders;
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            int index = 1;
            for (int hop = segment.firstHop(); hop <= segment.lastHop(); hop++) {
                ps.setInt(index++, scheduleId);
                ps.setInt(index++, seatId);
                ps.setInt(index++, hop);
                ps.setInt(index++, travellerId);
            }
            ps.executeUpdate();
        } catch (SQLException e) {
            if (SqlErrors.isUniqueViolation(e, SEAT_HOP_CONSTRAINT)) {
                throw new SeatAlreadyTakenException(seatId, e);
            }
            throw e;
        }
    }

    /** Deletes the traveller's hop rows, making the seat free again for those hops. */
    public int releaseForTraveller(Connection connection, int travellerId) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("DELETE FROM SeatReservations WHERE BookingPassengerId = ?")) {
            ps.setInt(1, travellerId);
            return ps.executeUpdate();
        }
    }
}
