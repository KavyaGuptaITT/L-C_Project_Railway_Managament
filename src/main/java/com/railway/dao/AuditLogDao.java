package com.railway.dao;

import com.railway.model.AuditEntry;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** SQL for the AuditLogs table. */
public class AuditLogDao {

    public void insert(Connection connection, Optional<Integer> userId, String action, String entityName,
                       String entityId, String details) throws SQLException {
        String sql = "INSERT INTO AuditLogs (UserId, Action, EntityName, EntityId, Details) VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            JdbcValues.setOptionalInt(ps, 1, userId);
            ps.setString(2, action);
            ps.setString(3, entityName);
            ps.setString(4, entityId);
            ps.setString(5, details);
            ps.executeUpdate();
        }
    }

    public List<AuditEntry> findRecent(Connection connection, int limit) throws SQLException {
        String sql = """
                SELECT TOP (?) a.AuditId, COALESCE(u.LoginId, 'SYSTEM') AS Actor, a.Action, a.EntityName,
                       COALESCE(a.EntityId, '') AS EntityId, COALESCE(a.Details, '') AS Details, a.CreatedAt
                FROM AuditLogs a
                LEFT JOIN Users u ON u.UserId = a.UserId
                ORDER BY a.AuditId DESC""";
        List<AuditEntry> entries = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    entries.add(new AuditEntry(
                            rs.getLong("AuditId"),
                            rs.getString("Actor"),
                            rs.getString("Action"),
                            rs.getString("EntityName"),
                            rs.getString("EntityId"),
                            rs.getString("Details"),
                            JdbcValues.dateTime(rs, "CreatedAt")));
                }
            }
        }
        return entries;
    }
}
