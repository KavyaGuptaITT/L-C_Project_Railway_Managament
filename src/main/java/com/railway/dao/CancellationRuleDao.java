package com.railway.dao;

import com.railway.model.CancellationRule;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/** SQL for the CancellationRules table. */
public class CancellationRuleDao {

    public List<CancellationRule> findActive(Connection connection) throws SQLException {
        String sql = """
                SELECT CancellationRuleId, MinHoursBefore, MaxHoursBefore, ChargePercent
                FROM CancellationRules WHERE IsActive = 1 ORDER BY MinHoursBefore DESC""";
        List<CancellationRule> rules = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                rules.add(new CancellationRule(
                        rs.getInt("CancellationRuleId"),
                        rs.getInt("MinHoursBefore"),
                        JdbcValues.optionalInt(rs, "MaxHoursBefore"),
                        rs.getBigDecimal("ChargePercent")));
            }
        }
        return rules;
    }

    public void insert(Connection connection, CancellationRule rule) throws SQLException {
        String sql = "INSERT INTO CancellationRules (MinHoursBefore, MaxHoursBefore, ChargePercent) VALUES (?, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, rule.minHoursBefore());
            JdbcValues.setOptionalInt(ps, 2, rule.maxHoursBefore());
            ps.setBigDecimal(3, rule.chargePercent());
            ps.executeUpdate();
        }
    }

    /** Returns false if no active rule has this id. */
    public boolean deactivate(Connection connection, int ruleId) throws SQLException {
        String sql = "UPDATE CancellationRules SET IsActive = 0 WHERE CancellationRuleId = ? AND IsActive = 1";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, ruleId);
            return ps.executeUpdate() == 1;
        }
    }
}
