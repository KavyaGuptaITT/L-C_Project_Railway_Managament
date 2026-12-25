package com.railway.dao;

import com.railway.model.Station;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** SQL for the Stations table. */
public class StationDao {

    private static final String SELECT_COLUMNS =
            "SELECT StationId, StationCode, StationName, City, State, IsActive FROM Stations ";

    public int insert(Connection connection, Station station) throws SQLException {
        String sql = "INSERT INTO Stations (StationCode, StationName, City, State) VALUES (?, ?, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, station.code());
            ps.setString(2, station.name());
            ps.setString(3, station.city());
            ps.setString(4, station.state());
            ps.executeUpdate();
            return JdbcValues.generatedKey(ps);
        }
    }

    public void update(Connection connection, Station station) throws SQLException {
        String sql = "UPDATE Stations SET StationName = ?, City = ?, State = ? WHERE StationId = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, station.name());
            ps.setString(2, station.city());
            ps.setString(3, station.state());
            ps.setInt(4, station.stationId());
            ps.executeUpdate();
        }
    }

    public void setActive(Connection connection, int stationId, boolean active) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("UPDATE Stations SET IsActive = ? WHERE StationId = ?")) {
            ps.setBoolean(1, active);
            ps.setInt(2, stationId);
            ps.executeUpdate();
        }
    }

    public Optional<Station> findByCode(Connection connection, String code) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(SELECT_COLUMNS + "WHERE StationCode = ?")) {
            ps.setString(1, code);
            return findOne(ps);
        }
    }

    public Optional<Station> findById(Connection connection, int stationId) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(SELECT_COLUMNS + "WHERE StationId = ?")) {
            ps.setInt(1, stationId);
            return findOne(ps);
        }
    }

    public List<Station> findAll(Connection connection) throws SQLException {
        List<Station> stations = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(SELECT_COLUMNS + "ORDER BY StationCode");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                stations.add(mapStation(rs));
            }
        }
        return stations;
    }

    private Optional<Station> findOne(PreparedStatement ps) throws SQLException {
        try (ResultSet rs = ps.executeQuery()) {
            return rs.next() ? Optional.of(mapStation(rs)) : Optional.empty();
        }
    }

    static Station mapStation(ResultSet rs) throws SQLException {
        return new Station(
                rs.getInt("StationId"),
                rs.getString("StationCode"),
                rs.getString("StationName"),
                rs.getString("City"),
                rs.getString("State"),
                rs.getBoolean("IsActive"));
    }
}
