package com.railway.ui.passenger;

import com.railway.model.UserSession;
import com.railway.ui.ConsoleIO;
import com.railway.ui.Menu;

import java.util.List;

/** The passenger menu shown after a passenger logs in. */
public class PassengerScreen {

    private final ConsoleIO io;
    private final TrainSearchScreen searchScreen;
    private final BookingScreen bookingScreen;
    private final BookingViewScreen bookingViewScreen;
    private final CancellationScreen cancellationScreen;
    private final ProfileScreen profileScreen;

    public PassengerScreen(ConsoleIO io, TrainSearchScreen searchScreen, BookingScreen bookingScreen,
                           BookingViewScreen bookingViewScreen, CancellationScreen cancellationScreen,
                           ProfileScreen profileScreen) {
        this.io = io;
        this.searchScreen = searchScreen;
        this.bookingScreen = bookingScreen;
        this.bookingViewScreen = bookingViewScreen;
        this.cancellationScreen = cancellationScreen;
        this.profileScreen = profileScreen;
    }

    public void open(UserSession passenger) {
        new Menu(io, "PASSENGER MENU - " + passenger.loginId(), List.of(
                new Menu.Option("Search Trains", searchScreen::searchTrains),
                new Menu.Option("Book Ticket", () -> bookingScreen.bookTicket(passenger)),
                new Menu.Option("PNR Status", () -> bookingViewScreen.showPnrStatus(passenger)),
                new Menu.Option("Cancel Ticket", () -> cancellationScreen.cancelTicket(passenger)),
                new Menu.Option("Booking History", () -> bookingViewScreen.showHistory(passenger)),
                new Menu.Option("View / Update Profile", () -> profileScreen.open(passenger))),
                "Logout").run();
    }
}
