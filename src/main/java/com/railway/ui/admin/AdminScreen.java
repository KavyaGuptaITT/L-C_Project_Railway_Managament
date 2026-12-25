package com.railway.ui.admin;

import com.railway.model.UserSession;
import com.railway.ui.ConsoleIO;
import com.railway.ui.Menu;

import java.util.List;

/** The administrator menu shown after an administrator logs in. */
public class AdminScreen {

    private final ConsoleIO io;
    private final TrainAdminScreen trainAdminScreen;
    private final StationRouteAdminScreen stationRouteAdminScreen;
    private final ScheduleAdminScreen scheduleAdminScreen;
    private final BookingAdminScreen bookingAdminScreen;
    private final ReportScreen reportScreen;

    public AdminScreen(ConsoleIO io, TrainAdminScreen trainAdminScreen, StationRouteAdminScreen stationRouteAdminScreen,
                       ScheduleAdminScreen scheduleAdminScreen, BookingAdminScreen bookingAdminScreen,
                       ReportScreen reportScreen) {
        this.io = io;
        this.trainAdminScreen = trainAdminScreen;
        this.stationRouteAdminScreen = stationRouteAdminScreen;
        this.scheduleAdminScreen = scheduleAdminScreen;
        this.bookingAdminScreen = bookingAdminScreen;
        this.reportScreen = reportScreen;
    }

    public void open(UserSession admin) {
        new Menu(io, "ADMINISTRATOR MENU - " + admin.loginId(), List.of(
                new Menu.Option("Manage Trains & Classes", () -> trainAdminScreen.open(admin)),
                new Menu.Option("Manage Stations & Routes", () -> stationRouteAdminScreen.open(admin)),
                new Menu.Option("Manage Schedules", () -> scheduleAdminScreen.open(admin)),
                new Menu.Option("Prepare Chart", () -> scheduleAdminScreen.prepareChart(admin)),
                new Menu.Option("View Bookings & Occupancy", () -> bookingAdminScreen.open(admin)),
                new Menu.Option("Reports", reportScreen::showBookingSummary),
                new Menu.Option("Audit Log", reportScreen::showAuditLog)),
                "Logout").run();
    }
}
