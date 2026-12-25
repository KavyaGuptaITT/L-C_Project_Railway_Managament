package com.railway.ui.passenger;

import com.railway.model.BookingDetails;
import com.railway.model.BookingRequest;
import com.railway.model.ClassAvailability;
import com.railway.model.FareBreakdown;
import com.railway.model.TravellerDetails;
import com.railway.model.UserSession;
import com.railway.model.enums.Gender;
import com.railway.service.BookingService;
import com.railway.service.validation.InputValidator;
import com.railway.ui.BookingPrinter;
import com.railway.ui.ConsoleIO;
import com.railway.ui.DisplayFormats;
import com.railway.ui.OperationCancelledException;
import com.railway.ui.Prompter;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** Book Ticket: pick a journey, enter travellers, confirm, and show the resulting PNR. */
public class BookingScreen {

    private final ConsoleIO io;
    private final Prompter prompter;
    private final TrainSearchScreen searchScreen;
    private final BookingService bookingService;
    private final BookingPrinter printer;
    private final int maxTravellers;

    public BookingScreen(ConsoleIO io, Prompter prompter, TrainSearchScreen searchScreen,
                         BookingService bookingService, BookingPrinter printer, int maxTravellers) {
        this.io = io;
        this.prompter = prompter;
        this.searchScreen = searchScreen;
        this.bookingService = bookingService;
        this.printer = printer;
        this.maxTravellers = maxTravellers;
    }

    public void bookTicket(UserSession passenger) {
        JourneySelection selection = searchScreen.selectJourney();
        int travellerCount = prompter.number("Number of travellers", 1, maxTravellers);
        requireRoomFor(selection.travelClass(), travellerCount);
        List<TravellerDetails> travellers = askTravellers(travellerCount);
        printSummary(selection, travellers.size());
        if (!prompter.confirm("Confirm booking and pay")) {
            throw new OperationCancelledException("Booking not confirmed.");
        }
        BookingDetails details = bookingService.book(passenger, new BookingRequest(passenger.userId(),
                selection.train().scheduleId(), selection.travelClass().travelClassId(),
                selection.train().sourceStationId(), selection.train().destinationStationId(), travellers));
        io.println();
        io.println("Booking successful!");
        printer.printDetails(details);
    }

    private void requireRoomFor(ClassAvailability travelClass, int travellerCount) {
        if (!travelClass.canAccommodate(travellerCount)) {
            throw new OperationCancelledException("Only " + travelClass.freeSeats() + " seat(s) and "
                    + travelClass.remainingWaitlistSlots() + " waiting-list place(s) are left in " + travelClass.classCode() + ".");
        }
    }

    private List<TravellerDetails> askTravellers(int count) {
        List<TravellerDetails> travellers = new ArrayList<>();
        for (int number = 1; number <= count; number++) {
            io.println("Traveller " + number + ":");
            String name = prompter.text("  Name", InputValidator::personName);
            int age = prompter.number("  Age", 1, 120);
            Gender gender = prompter.ask("  Gender (M/F/O)", Gender::fromCode);
            travellers.add(new TravellerDetails(name, age, gender));
        }
        return travellers;
    }

    private void printSummary(JourneySelection selection, int travellerCount) {
        ClassAvailability travelClass = selection.travelClass();
        FareBreakdown fare = travelClass.fare();
        int confirmed = Math.min(travellerCount, travelClass.freeSeats());
        io.println();
        io.println("Journey : " + selection.train().trainNumber() + " " + selection.train().sourceCode() + " -> "
                + selection.train().destinationCode() + " on " + DisplayFormats.dateTime(selection.train().departure()));
        io.println("Class   : " + travelClass.classCode() + " (" + selection.train().distanceKm() + " km)");
        io.println("Fare per traveller: base " + DisplayFormats.money(fare.baseFare()) + " + reservation "
                + DisplayFormats.money(fare.reservationCharge()) + " + tax " + DisplayFormats.money(fare.tax())
                + " = " + DisplayFormats.money(fare.total()));
        io.println("Total   : " + DisplayFormats.money(fare.total().multiply(BigDecimal.valueOf(travellerCount))));
        io.println("Expected: " + confirmed + " confirmed, " + (travellerCount - confirmed)
                + " waitlisted (final allocation happens when you confirm).");
    }
}
