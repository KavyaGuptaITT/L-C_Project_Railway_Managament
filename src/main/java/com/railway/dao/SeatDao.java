package com.railway.dao;

import com.railway.model.enums.BerthType;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/** SQL for the Seats table. */
public class SeatDao {

    /** Inserts seats 1..seatCount for one coach, with berth types from the class layout. */
    public void insertCoach(Connection connection, int travelClassId, String classCode,
                            String coachNumber, int seatCount) throws SQLException {
        String sql = "INSERT INTO Seats (TravelClassId, CoachNumber, SeatNumber, BerthType) VALUES (?, ?, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            for (int seatNumber = 1; seatNumber <= seatCount; seatNumber++) {
                ps.setInt(1, travelClassId);
                ps.setString(2, coachNumber);
                ps.setInt(3, seatNumber);
                ps.setString(4, BerthType.forSeat(classCode, seatNumber).name());
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    public boolean coachExists(Connection connection, int travelClassId, String coachNumber) throws SQLException {
        String sql = "SELECT COUNT(*) FROM Seats WHERE TravelClassId = ? AND CoachNumber = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, travelClassId);
            ps.setString(2, coachNumber);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1) > 0;
            }
        }
    }
}
