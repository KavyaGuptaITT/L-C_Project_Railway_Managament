package com.railway.dao;

import com.railway.model.PassengerProfile;
import com.railway.model.enums.Gender;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;

/** SQL for the Passengers (profile) table. */
public class PassengerDao {

    public void insert(Connection connection, PassengerProfile profile) throws SQLException {
        String sql = """
                INSERT INTO Passengers (UserId, FullName, Email, Phone, DateOfBirth, Gender)
                VALUES (?, ?, ?, ?, ?, ?)""";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, profile.userId());
            bindProfileFields(ps, profile, 2);
            ps.executeUpdate();
        }
    }

    public void update(Connection connection, PassengerProfile profile) throws SQLException {
        String sql = """
                UPDATE Passengers SET FullName = ?, Email = ?, Phone = ?, DateOfBirth = ?, Gender = ?
                WHERE UserId = ?""";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            bindProfileFields(ps, profile, 1);
            ps.setInt(6, profile.userId());
            ps.executeUpdate();
        }
    }

    public Optional<PassengerProfile> findByUserId(Connection connection, int userId) throws SQLException {
        String sql = "SELECT UserId, FullName, Email, Phone, DateOfBirth, Gender FROM Passengers WHERE UserId = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapProfile(rs)) : Optional.empty();
            }
        }
    }

    /** True if another user already uses this email address. */
    public boolean isEmailTakenByOtherUser(Connection connection, String email, int userId) throws SQLException {
        String sql = "SELECT COUNT(*) FROM Passengers WHERE Email = ? AND UserId <> ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, email);
            ps.setInt(2, userId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1) > 0;
            }
        }
    }

    private void bindProfileFields(PreparedStatement ps, PassengerProfile profile, int firstIndex) throws SQLException {
        ps.setString(firstIndex, profile.fullName());
        ps.setString(firstIndex + 1, profile.email());
        ps.setString(firstIndex + 2, profile.phone());
        ps.setDate(firstIndex + 3, Date.valueOf(profile.dateOfBirth()));
        ps.setString(firstIndex + 4, profile.gender().name());
    }

    private PassengerProfile mapProfile(ResultSet rs) throws SQLException {
        return new PassengerProfile(
                rs.getInt("UserId"),
                rs.getString("FullName"),
                rs.getString("Email"),
                rs.getString("Phone"),
                rs.getDate("DateOfBirth").toLocalDate(),
                Gender.fromCode(rs.getString("Gender")));
    }
}
