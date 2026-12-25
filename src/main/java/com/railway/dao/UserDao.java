package com.railway.dao;

import com.railway.model.HashedPassword;
import com.railway.model.User;
import com.railway.model.enums.Role;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Optional;

/** SQL for the Users table. */
public class UserDao {

    public int insert(Connection connection, String loginId, HashedPassword password, Role role) throws SQLException {
        String sql = "INSERT INTO Users (LoginId, PasswordHash, Salt, Role) VALUES (?, ?, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, loginId);
            ps.setString(2, password.hash());
            ps.setString(3, password.salt());
            ps.setString(4, role.name());
            ps.executeUpdate();
            return JdbcValues.generatedKey(ps);
        }
    }

    public Optional<User> findByLoginId(Connection connection, String loginId) throws SQLException {
        String sql = "SELECT UserId, LoginId, PasswordHash, Salt, Role, IsActive FROM Users WHERE LoginId = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, loginId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapUser(rs)) : Optional.empty();
            }
        }
    }

    public boolean existsByLoginId(Connection connection, String loginId) throws SQLException {
        return findByLoginId(connection, loginId).isPresent();
    }

    public boolean existsActiveWithRole(Connection connection, Role role) throws SQLException {
        String sql = "SELECT COUNT(*) FROM Users WHERE Role = ? AND IsActive = 1";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, role.name());
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1) > 0;
            }
        }
    }

    public void updatePassword(Connection connection, int userId, HashedPassword password) throws SQLException {
        String sql = "UPDATE Users SET PasswordHash = ?, Salt = ? WHERE UserId = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, password.hash());
            ps.setString(2, password.salt());
            ps.setInt(3, userId);
            ps.executeUpdate();
        }
    }

    private User mapUser(ResultSet rs) throws SQLException {
        return new User(
                rs.getInt("UserId"),
                rs.getString("LoginId"),
                new HashedPassword(rs.getString("PasswordHash"), rs.getString("Salt")),
                Role.valueOf(rs.getString("Role")),
                rs.getBoolean("IsActive"));
    }
}
