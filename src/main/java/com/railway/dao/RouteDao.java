package com.railway.dao;

import com.railway.model.RouteStop;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/** SQL for the TrainRoutes table. */
public class RouteDao {

    public List<RouteStop> findStops(Connection connection, int trainId) throws SQLException {
        String sql = """
                SELECT r.RouteId, r.TrainId, r.StationId, s.StationCode, s.StationName, r.StopSequence,
                       r.DistanceFromOriginKm, r.ArrivalTime, r.DepartureTime, r.DayOffset
                FROM TrainRoutes r
                JOIN Stations s ON s.StationId = r.StationId
                WHERE r.TrainId = ? AND r.IsActive = 1
                ORDER BY r.StopSequence""";
        List<RouteStop> stops = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, trainId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    stops.add(mapStop(rs));
                }
            }
        }
        return stops;
    }

    public void insert(Connection connection, RouteStop stop) throws SQLException {
        String sql = """
                INSERT INTO TrainRoutes (TrainId, StationId, StopSequence, DistanceFromOriginKm,
                                         ArrivalTime, DepartureTime, DayOffset)
                VALUES (?, ?, ?, ?, ?, ?, ?)""";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, stop.trainId());
            ps.setInt(2, stop.stationId());
            ps.setInt(3, stop.stopSequence());
            ps.setInt(4, stop.distanceFromOriginKm());
            JdbcValues.setOptionalTime(ps, 5, stop.arrivalTime());
            JdbcValues.setOptionalTime(ps, 6, stop.departureTime());
            ps.setInt(7, stop.dayOffset());
            ps.executeUpdate();
        }
    }

    /** Sets a stop's departure time; used when a new stop is appended after the old final stop. */
    public void updateDepartureTime(Connection connection, RouteStop stop) throws SQLException {
        String sql = "UPDATE TrainRoutes SET DepartureTime = ? WHERE RouteId = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            JdbcValues.setOptionalTime(ps, 1, stop.departureTime());
            ps.setInt(2, stop.routeId());
            ps.executeUpdate();
        }
    }

    /** Hard delete; only allowed by the service while the train has no bookings. */
    public void delete(Connection connection, int routeId) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("DELETE FROM TrainRoutes WHERE RouteId = ?")) {
            ps.setInt(1, routeId);
            ps.executeUpdate();
        }
    }

    private RouteStop mapStop(ResultSet rs) throws SQLException {
        return new RouteStop(
                rs.getInt("RouteId"),
                rs.getInt("TrainId"),
                rs.getInt("StationId"),
                rs.getString("StationCode"),
                rs.getString("StationName"),
                rs.getInt("StopSequence"),
                rs.getInt("DistanceFromOriginKm"),
                JdbcValues.optionalTime(rs, "ArrivalTime"),
                JdbcValues.optionalTime(rs, "DepartureTime"),
                rs.getInt("DayOffset"));
    }
}
