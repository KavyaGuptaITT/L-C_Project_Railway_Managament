package com.railway;

import com.railway.config.AppConfig;
import com.railway.dao.DatabaseHealthDao;
import com.railway.db.ConnectionProvider;
import com.railway.db.TransactionManager;
import com.railway.exception.ConfigurationException;
import com.railway.ui.BookingPrinter;
import com.railway.ui.ConsoleIO;
import com.railway.ui.Prompter;
import com.railway.ui.StartScreen;
import com.railway.ui.TablePrinter;
import com.railway.ui.admin.AdminScreen;
import com.railway.ui.admin.BookingAdminScreen;
import com.railway.ui.admin.PricingRulesScreen;
import com.railway.ui.admin.ReportScreen;
import com.railway.ui.admin.ScheduleAdminScreen;
import com.railway.ui.admin.StationRouteAdminScreen;
import com.railway.ui.admin.TrainAdminScreen;
import com.railway.ui.passenger.BookingScreen;
import com.railway.ui.passenger.BookingViewScreen;
import com.railway.ui.passenger.CancellationScreen;
import com.railway.ui.passenger.PassengerScreen;
import com.railway.ui.passenger.ProfileScreen;
import com.railway.ui.passenger.TrainSearchScreen;

import java.time.Clock;

/**
 * Starts the application: checks the schema, runs start-up housekeeping and opens
 * the start menu. Screens are created here; services come from {@link ServiceRegistry}.
 */
public final class RailwayApplication {

    private static final int EXPECTED_TABLE_COUNT = 15;

    private final ConsoleIO io;
    private final TransactionManager transactionManager;
    private final ServiceRegistry services;
    private final StartScreen startScreen;

    public RailwayApplication(AppConfig config, ConnectionProvider connectionProvider, ConsoleIO io, Clock clock) {
        this.io = io;
        this.transactionManager = new TransactionManager(connectionProvider);
        this.services = ServiceRegistry.create(config, transactionManager, clock);
        this.startScreen = createScreens(config, clock);
    }

    public void run() {
        verifySchemaInstalled();
        int closedRuns = services.chart().closeDepartedRuns();
        if (closedRuns > 0) {
            io.println("Housekeeping: " + closedRuns + " departed run(s) closed and their waiting lists refunded.");
        }
        startScreen.open();
    }

    private void verifySchemaInstalled() {
        int tables = transactionManager.withConnection(new DatabaseHealthDao()::countTables);
        if (tables < EXPECTED_TABLE_COUNT) {
            throw new ConfigurationException("The database has " + tables + " tables but " + EXPECTED_TABLE_COUNT
                    + " are expected. Run database/schema.sql and database/seed.sql first.");
        }
    }

    private StartScreen createScreens(AppConfig config, Clock clock) {
        Prompter prompter = new Prompter(io);
        TablePrinter table = new TablePrinter(io);
        BookingPrinter bookingPrinter = new BookingPrinter(io, table);
        TrainSearchScreen searchScreen = new TrainSearchScreen(io, prompter, table, services.search());
        PassengerScreen passengerScreen = new PassengerScreen(io, searchScreen,
                new BookingScreen(io, prompter, searchScreen, services.booking(), bookingPrinter,
                        config.getMaxPassengersPerBooking()),
                new BookingViewScreen(prompter, services.bookingQuery(), bookingPrinter),
                new CancellationScreen(prompter, services.bookingQuery(), services.cancellation(), bookingPrinter),
                new ProfileScreen(io, prompter, services.profile(), services.auth()));
        AdminScreen adminScreen = new AdminScreen(io,
                new TrainAdminScreen(io, prompter, table, services.trains(),
                        new PricingRulesScreen(io, prompter, table, services.pricingRules())),
                new StationRouteAdminScreen(io, prompter, table, services.stations(), services.routes()),
                new ScheduleAdminScreen(io, prompter, table, services.schedules(), services.chart()),
                new BookingAdminScreen(io, prompter, table, services.bookingQuery(), services.reports(),
                        services.schedules(), bookingPrinter),
                new ReportScreen(io, prompter, table, services.reports()));
        return new StartScreen(io, prompter, services.auth(), passengerScreen, adminScreen, clock);
    }
}
