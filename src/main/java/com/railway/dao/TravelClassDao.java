package com.railway.dao;

import com.railway.model.TravelClass;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** SQL for the TravelClasses table. */
public class TravelClassDao {

    private static final String SELECT_COLUMNS = """
            SELECT tc.TravelClassId, tc.TrainId, tc.ClassCode, fr.ClassName, tc.WaitlistLimit, tc.IsActive,
                   (SELECT COUNT(*) FROM Seats s WHERE s.TravelClassId = tc.TravelClassId AND s.IsActive = 1) AS SeatCount
            FROM TravelClasses tc
            JOIN FareRules fr ON fr.ClassCode = tc.ClassCode
            """;

    public int insert(Connection connection, int trainId, String classCode, int waitlistLimit) throws SQLException {
        String sql = "INSERT INTO TravelClasses (TrainId, ClassCode, WaitlistLimit) VALUES (?, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, trainId);
            ps.setString(2, classCode);
            ps.setInt(3, waitlistLimit);
            ps.executeUpdate();
            return JdbcValues.generatedKey(ps);
        }
    }

    public List<TravelClass> findByTrain(Connection connection, int trainId) throws SQLException {
        List<TravelClass> classes = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(SELECT_COLUMNS + "WHERE tc.TrainId = ? ORDER BY tc.ClassCode")) {
            ps.setInt(1, trainId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    classes.add(mapTravelClass(rs));
                }
            }
        }
        return classes;
    }

    public Optional<TravelClass> findById(Connection connection, int travelClassId) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(SELECT_COLUMNS + "WHERE tc.TravelClassId = ?")) {
            ps.setInt(1, travelClassId);
            return findOne(ps);
        }
    }

    public Optional<TravelClass> findByTrainAndCode(Connection connection, int trainId, String classCode) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(SELECT_COLUMNS + "WHERE tc.TrainId = ? AND tc.ClassCode = ?")) {
            ps.setInt(1, trainId);
            ps.setString(2, classCode);
            return findOne(ps);
        }
    }

    public void updateWaitlistLimit(Connection connection, int travelClassId, int waitlistLimit) throws SQLException {
        String sql = "UPDATE TravelClasses SET WaitlistLimit = ? WHERE TravelClassId = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, waitlistLimit);
            ps.setInt(2, travelClassId);
            ps.executeUpdate();
        }
    }

    public void setActive(Connection connection, int travelClassId, boolean active) throws SQLException {
        String sql = "UPDATE TravelClasses SET IsActive = ? WHERE TravelClassId = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setBoolean(1, active);
            ps.setInt(2, travelClassId);
            ps.executeUpdate();
        }
    }

    private Optional<TravelClass> findOne(PreparedStatement ps) throws SQLException {
        try (ResultSet rs = ps.executeQuery()) {
            return rs.next() ? Optional.of(mapTravelClass(rs)) : Optional.empty();
        }
    }

    private TravelClass mapTravelClass(ResultSet rs) throws SQLException {
        return new TravelClass(
                rs.getInt("TravelClassId"),
                rs.getInt("TrainId"),
                rs.getString("ClassCode"),
                rs.getString("ClassName"),
                rs.getInt("WaitlistLimit"),
                rs.getInt("SeatCount"),
                rs.getBoolean("IsActive"));
    }
}
