package com.railway;

import com.railway.config.AppConfig;
import com.railway.db.DriverManagerConnectionProvider;
import com.railway.exception.ConfigurationException;
import com.railway.exception.DataAccessException;
import com.railway.ui.ConsoleIO;
import com.railway.ui.InputClosedException;

import java.time.Clock;

/** Entry point of the Railway Management System console application. */
public final class Main {

    private Main() {
    }

    public static void main(String[] args) {
        printBanner();
        try {
            AppConfig config = AppConfig.load();
            ConsoleIO io = new ConsoleIO(System.in, System.out);
            new RailwayApplication(config, new DriverManagerConnectionProvider(config), io, Clock.systemDefaultZone()).run();
        } catch (ConfigurationException e) {
            exitWithError("Configuration problem: " + e.getMessage());
        } catch (DataAccessException e) {
            exitWithError("Cannot reach the database: " + e.getMessage()
                    + System.lineSeparator() + "Check that SQL Server is running and config/config.properties is correct.");
        } catch (InputClosedException e) {
            System.out.println();
            System.out.println("Input closed. Goodbye!");
        }
    }

    private static void printBanner() {
        System.out.println("==============================================");
        System.out.println("        RAILWAY MANAGEMENT SYSTEM");
        System.out.println("     Core Java | SQL Server | JDBC");
        System.out.println("==============================================");
    }

    private static void exitWithError(String message) {
        System.err.println(message);
        System.exit(1);
    }
}
