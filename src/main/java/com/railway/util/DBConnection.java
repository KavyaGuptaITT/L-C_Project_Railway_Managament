package com.railway.util;

import com.railway.config.AppConfig;
import com.railway.exception.DataAccessException;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/**
 * Hands out JDBC connections to SQL Server.
 *
 * <p>Callers own the returned connection and must close it with
 * try-with-resources. For a multi-step unit of work, the service layer
 * opens one connection, calls {@code setAutoCommit(false)}, passes the same
 * connection to every DAO involved, and commits or rolls back.</p>
 */
public final class DBConnection {

    private DBConnection() {
    }

    public static Connection getConnection() {
        AppConfig config = AppConfig.getInstance();
        try {
            String user = config.getDbUser();
            if (user.isEmpty()) {
                // Windows / integrated authentication: credentials come from the URL
                return DriverManager.getConnection(config.getDbUrl());
            }
            return DriverManager.getConnection(config.getDbUrl(), user, config.getDbPassword());
        } catch (SQLException e) {
            throw new DataAccessException("Unable to connect to the database: " + e.getMessage(), e);
        }
    }

    /** Rolls back quietly; used in catch blocks where the original error matters more. */
    public static void rollbackQuietly(Connection connection) {
        if (connection == null) {
            return;
        }
        try {
            connection.rollback();
        } catch (SQLException ignored) {
            // original exception is reported by the caller
        }
    }
}
