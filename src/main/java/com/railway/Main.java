package com.railway;

import com.railway.config.AppConfig;
import com.railway.db.DriverManagerConnectionProvider;
import com.railway.exception.RailwayException;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * Entry point of the Railway Management System console application.
 *
 * <p>Step 1 (Design &amp; Project Setup): verifies the JDBC connection to
 * SQL Server and that the schema is installed. Login, registration and the
 * role-based menus are added in Step 2.</p>
 */
public class Main {

    private static final String COUNT_TABLES_SQL =
            "SELECT COUNT(*) FROM INFORMATION_SCHEMA.TABLES WHERE TABLE_TYPE = 'BASE TABLE'";

    public static void main(String[] args) {
        printBanner();
        try (Connection connection = new DriverManagerConnectionProvider(AppConfig.load()).openConnection()) {
            DatabaseMetaData meta = connection.getMetaData();
            System.out.println("Connected to : " + meta.getDatabaseProductName()
                    + " " + meta.getDatabaseProductVersion().split("\\s")[0]);
            System.out.println("Database     : " + connection.getCatalog());
            System.out.println("Tables found : " + countTables(connection) + " (expected 15)");
            System.out.println();
            System.out.println("Project setup verified. Login and menus arrive in Step 2.");
        } catch (RailwayException | SQLException e) {
            System.err.println("Startup failed: " + e.getMessage());
            System.err.println("Check config/config.properties (see config/config.properties.example).");
            System.exit(1);
        }
    }

    private static int countTables(Connection connection) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(COUNT_TABLES_SQL);
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }

    private static void printBanner() {
        System.out.println("==============================================");
        System.out.println("        RAILWAY MANAGEMENT SYSTEM");
        System.out.println("   Core Java | SQL Server | JDBC  (Step 1)");
        System.out.println("==============================================");
    }
}
