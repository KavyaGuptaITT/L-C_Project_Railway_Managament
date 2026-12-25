package com.railway.config;

import com.railway.exception.ConfigurationException;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Properties;

/**
 * Application settings read from {@code config/config.properties}.
 *
 * <p>Database settings can be overridden with environment variables
 * (RAILWAY_DB_URL, RAILWAY_DB_USER, RAILWAY_DB_PASSWORD), so credentials never
 * appear in source code. A different file can be chosen with
 * {@code -Drailway.config=path/to/file.properties}.</p>
 */
public final class AppConfig {

    private static final String CONFIG_PATH_PROPERTY = "railway.config";
    private static final Path DEFAULT_CONFIG_PATH = Paths.get("config", "config.properties");

    private final Properties properties;
    private final Path configPath;

    private AppConfig(Path configPath, Properties properties) {
        this.configPath = configPath;
        this.properties = properties;
    }

    public static AppConfig load() {
        String overridePath = System.getProperty(CONFIG_PATH_PROPERTY);
        Path path = overridePath == null ? DEFAULT_CONFIG_PATH : Paths.get(overridePath);
        return fromFile(path);
    }

    public static AppConfig fromFile(Path path) {
        return new AppConfig(path, readProperties(path));
    }

    public String getDbUrl() {
        return getRequired("db.url", "RAILWAY_DB_URL");
    }

    public String getDbUser() {
        return getOptional("db.user", "RAILWAY_DB_USER");
    }

    public String getDbPassword() {
        return getOptional("db.password", "RAILWAY_DB_PASSWORD");
    }

    public int getBookingAdvanceDays() {
        return getPositiveInt("booking.advance.days", 60);
    }

    public int getMaxPassengersPerBooking() {
        return getPositiveInt("booking.max.passengers", 6);
    }

    private static Properties readProperties(Path path) {
        Properties loaded = new Properties();
        if (!Files.exists(path)) {
            return loaded;
        }
        try (InputStream in = Files.newInputStream(path)) {
            loaded.load(in);
            return loaded;
        } catch (IOException e) {
            throw new ConfigurationException("Could not read configuration file " + path.toAbsolutePath(), e);
        }
    }

    private String getRequired(String key, String envVar) {
        String value = getOptional(key, envVar);
        if (value.isEmpty()) {
            throw new ConfigurationException("Missing setting '" + key + "'. Set it in "
                    + configPath + " or in the " + envVar + " environment variable.");
        }
        return value;
    }

    private String getOptional(String key, String envVar) {
        String fromEnvironment = System.getenv(envVar);
        if (fromEnvironment != null && !fromEnvironment.isBlank()) {
            return fromEnvironment.trim();
        }
        return properties.getProperty(key, "").trim();
    }

    private int getPositiveInt(String key, int defaultValue) {
        String value = properties.getProperty(key, "").trim();
        if (value.isEmpty()) {
            return defaultValue;
        }
        try {
            int parsed = Integer.parseInt(value);
            if (parsed <= 0) {
                throw new ConfigurationException("Setting '" + key + "' must be greater than zero, found: " + value);
            }
            return parsed;
        } catch (NumberFormatException e) {
            throw new ConfigurationException("Setting '" + key + "' must be a whole number, found: " + value, e);
        }
    }
}
