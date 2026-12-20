package com.railway.config;

import com.railway.exception.ConfigurationException;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Properties;

/**
 * Loads application settings from {@code config/config.properties}.
 * Environment variables (RAILWAY_DB_URL, RAILWAY_DB_USER, RAILWAY_DB_PASSWORD)
 * override file values, so credentials never need to be hardcoded in source.
 */
public final class AppConfig {

    private static final Path DEFAULT_CONFIG_PATH = Paths.get("config", "config.properties");
    private static AppConfig instance;

    private final Properties properties = new Properties();

    private AppConfig(Path configPath) {
        if (Files.exists(configPath)) {
            try (InputStream in = Files.newInputStream(configPath)) {
                properties.load(in);
            } catch (IOException e) {
                throw new ConfigurationException("Could not read " + configPath.toAbsolutePath(), e);
            }
        }
    }

    public static synchronized AppConfig getInstance() {
        if (instance == null) {
            instance = new AppConfig(DEFAULT_CONFIG_PATH);
        }
        return instance;
    }

    public String getDbUrl() {
        return getRequired("db.url", "RAILWAY_DB_URL");
    }

    public String getDbUser() {
        return getOptional("db.user", "RAILWAY_DB_USER", "");
    }

    public String getDbPassword() {
        return getOptional("db.password", "RAILWAY_DB_PASSWORD", "");
    }

    public int getBookingAdvanceDays() {
        return getInt("booking.advance.days", 60);
    }

    public int getMaxPassengersPerBooking() {
        return getInt("booking.max.passengers", 6);
    }

    private String getRequired(String key, String envVar) {
        String value = getOptional(key, envVar, null);
        if (value == null || value.isBlank()) {
            throw new ConfigurationException("Missing setting '" + key + "'. Set it in "
                    + DEFAULT_CONFIG_PATH + " or the " + envVar + " environment variable.");
        }
        return value;
    }

    private String getOptional(String key, String envVar, String defaultValue) {
        String env = System.getenv(envVar);
        if (env != null && !env.isBlank()) {
            return env.trim();
        }
        String value = properties.getProperty(key);
        return value != null ? value.trim() : defaultValue;
    }

    private int getInt(String key, int defaultValue) {
        String value = properties.getProperty(key);
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            throw new ConfigurationException("Setting '" + key + "' must be a number, found: " + value, e);
        }
    }
}
