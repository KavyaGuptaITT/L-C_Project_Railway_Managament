package com.railway.dao;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Time;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Optional;

/**
 * Converts between nullable SQL columns and {@link Optional}, so no DAO
 * hands {@code null} to the rest of the application.
 */
final class JdbcValues {

    private JdbcValues() {
    }

    static Optional<Integer> optionalInt(ResultSet rs, String column) throws SQLException {
        int value = rs.getInt(column);
        return rs.wasNull() ? Optional.empty() : Optional.of(value);
    }

    static Optional<LocalTime> optionalTime(ResultSet rs, String column) throws SQLException {
        Time value = rs.getTime(column);
        return value == null ? Optional.empty() : Optional.of(value.toLocalTime());
    }

    static LocalDateTime dateTime(ResultSet rs, String column) throws SQLException {
        return rs.getTimestamp(column).toLocalDateTime();
    }

    static void setOptionalInt(PreparedStatement ps, int index, Optional<Integer> value) throws SQLException {
        if (value.isPresent()) {
            ps.setInt(index, value.get());
        } else {
            ps.setNull(index, Types.INTEGER);
        }
    }

    static void setOptionalTime(PreparedStatement ps, int index, Optional<LocalTime> value) throws SQLException {
        if (value.isPresent()) {
            ps.setTime(index, Time.valueOf(value.get()));
        } else {
            ps.setNull(index, Types.TIME);
        }
    }

    static void setDateTime(PreparedStatement ps, int index, LocalDateTime value) throws SQLException {
        ps.setTimestamp(index, Timestamp.valueOf(value));
    }

    static int generatedKey(PreparedStatement ps) throws SQLException {
        try (ResultSet keys = ps.getGeneratedKeys()) {
            if (!keys.next()) {
                throw new SQLException("The database did not return a generated key.");
            }
            return keys.getInt(1);
        }
    }
}
