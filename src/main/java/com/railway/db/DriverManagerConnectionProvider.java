package com.railway.db;

import com.railway.config.AppConfig;
import com.railway.exception.DataAccessException;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/** Creates SQL Server connections from the settings in {@link AppConfig}. */
public class DriverManagerConnectionProvider implements ConnectionProvider {

    private final String url;
    private final String user;
    private final String password;

    public DriverManagerConnectionProvider(AppConfig config) {
        this.url = config.getDbUrl();
        this.user = config.getDbUser();
        this.password = config.getDbPassword();
    }

    @Override
    public Connection openConnection() {
        try {
            if (usesIntegratedSecurity()) {
                return DriverManager.getConnection(url);
            }
            return DriverManager.getConnection(url, user, password);
        } catch (SQLException e) {
            throw new DataAccessException("Unable to connect to the database: " + e.getMessage(), e);
        }
    }

    private boolean usesIntegratedSecurity() {
        return user.isEmpty();
    }
}
