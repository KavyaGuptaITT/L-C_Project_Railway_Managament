package com.railway.dao;

import com.railway.model.FareRule;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** SQL for the FareRules table. */
public class FareRuleDao {

    private static final String SELECT_COLUMNS =
            "SELECT ClassCode, ClassName, RatePerKm, ReservationCharge, TaxPercent FROM FareRules ";

    public List<FareRule> findAll(Connection connection) throws SQLException {
        List<FareRule> rules = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(SELECT_COLUMNS + "WHERE IsActive = 1 ORDER BY ClassCode");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                rules.add(mapRule(rs));
            }
        }
        return rules;
    }

    public Optional<FareRule> findByClassCode(Connection connection, String classCode) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(SELECT_COLUMNS + "WHERE ClassCode = ? AND IsActive = 1")) {
            ps.setString(1, classCode);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRule(rs)) : Optional.empty();
            }
        }
    }

    public void update(Connection connection, FareRule rule) throws SQLException {
        String sql = "UPDATE FareRules SET RatePerKm = ?, ReservationCharge = ?, TaxPercent = ? WHERE ClassCode = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setBigDecimal(1, rule.ratePerKm());
            ps.setBigDecimal(2, rule.reservationCharge());
            ps.setBigDecimal(3, rule.taxPercent());
            ps.setString(4, rule.classCode());
            ps.executeUpdate();
        }
    }

    private FareRule mapRule(ResultSet rs) throws SQLException {
        return new FareRule(
                rs.getString("ClassCode"),
                rs.getString("ClassName"),
                rs.getBigDecimal("RatePerKm"),
                rs.getBigDecimal("ReservationCharge"),
                rs.getBigDecimal("TaxPercent"));
    }
}
