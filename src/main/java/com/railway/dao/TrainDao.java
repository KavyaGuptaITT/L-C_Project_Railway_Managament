package com.railway.dao;

import com.railway.model.Train;
import com.railway.model.enums.TrainType;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** SQL for the Trains table. */
public class TrainDao {

    private static final String SELECT_COLUMNS = "SELECT TrainId, TrainNumber, TrainName, TrainType, IsActive FROM Trains ";

    public int insert(Connection connection, Train train) throws SQLException {
        String sql = "INSERT INTO Trains (TrainNumber, TrainName, TrainType) VALUES (?, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, train.trainNumber());
            ps.setString(2, train.trainName());
            ps.setString(3, train.trainType().name());
            ps.executeUpdate();
            return JdbcValues.generatedKey(ps);
        }
    }

    public void update(Connection connection, Train train) throws SQLException {
        String sql = "UPDATE Trains SET TrainName = ?, TrainType = ? WHERE TrainId = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, train.trainName());
            ps.setString(2, train.trainType().name());
            ps.setInt(3, train.trainId());
            ps.executeUpdate();
        }
    }

    public void setActive(Connection connection, int trainId, boolean active) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("UPDATE Trains SET IsActive = ? WHERE TrainId = ?")) {
            ps.setBoolean(1, active);
            ps.setInt(2, trainId);
            ps.executeUpdate();
        }
    }

    public Optional<Train> findByNumber(Connection connection, String trainNumber) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(SELECT_COLUMNS + "WHERE TrainNumber = ?")) {
            ps.setString(1, trainNumber);
            return findOne(ps);
        }
    }

    public Optional<Train> findById(Connection connection, int trainId) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(SELECT_COLUMNS + "WHERE TrainId = ?")) {
            ps.setInt(1, trainId);
            return findOne(ps);
        }
    }

    public List<Train> findAll(Connection connection) throws SQLException {
        List<Train> trains = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(SELECT_COLUMNS + "ORDER BY TrainNumber");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                trains.add(mapTrain(rs));
            }
        }
        return trains;
    }

    private Optional<Train> findOne(PreparedStatement ps) throws SQLException {
        try (ResultSet rs = ps.executeQuery()) {
            return rs.next() ? Optional.of(mapTrain(rs)) : Optional.empty();
        }
    }

    private Train mapTrain(ResultSet rs) throws SQLException {
        return new Train(
                rs.getInt("TrainId"),
                rs.getString("TrainNumber"),
                rs.getString("TrainName"),
                TrainType.valueOf(rs.getString("TrainType")),
                rs.getBoolean("IsActive"));
    }
}
