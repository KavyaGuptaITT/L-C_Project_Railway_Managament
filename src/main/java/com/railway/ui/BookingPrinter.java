package com.railway.ui;

import com.railway.model.BookingDetails;
import com.railway.model.BookingJourney;
import com.railway.model.CancellationOutcome;
import com.railway.model.PaymentTransaction;
import com.railway.model.PromotionNotice;
import com.railway.model.Traveller;
import com.railway.model.TravellerRefund;

import java.util.List;
import java.util.stream.IntStream;

/** Prints PNR details, booking history, refunds and waiting-list notifications. */
public class BookingPrinter {

    private final ConsoleIO io;
    private final TablePrinter table;

    public BookingPrinter(ConsoleIO io, TablePrinter table) {
        this.io = io;
        this.table = table;
    }

    public void printDetails(BookingDetails details) {
        printJourney(details.journey());
        io.println("Travellers:");
        table.print(List.of("#", "Name", "Age", "Gender", "Status", "Fare"),
                numberedTravellers(details.travellers()));
        io.println("Payments:");
        table.print(List.of("Date", "Type", "Amount", "Cancellation charge", "Remarks"),
                details.payments().stream().map(this::paymentRow).toList());
    }

    public void printHistory(List<BookingJourney> journeys) {
        table.print(List.of("PNR", "Train", "From", "To", "Departure", "Class", "Fare", "Status"),
                journeys.stream().map(journey -> List.of(journey.pnr(), journey.trainNumber(),
                        journey.source().code(), journey.destination().code(),
                        DisplayFormats.dateTime(journey.departure()), journey.classCode(),
                        DisplayFormats.money(journey.booking().totalFare()),
                        journey.booking().status().name())).toList());
    }

    public void printCancellation(CancellationOutcome outcome) {
        io.println("Cancellation recorded for PNR " + outcome.pnr() + ":");
        table.print(List.of("Traveller", "Was", "Fare", "Charge", "Refund"),
                outcome.refunds().stream().map(this::refundRow).toList());
        io.println("Total refund: " + DisplayFormats.money(outcome.totalRefund()));
        io.println("Booking status is now: " + outcome.newStatus());
        printNotifications(outcome.promotions());
    }

    public void printNotifications(List<PromotionNotice> notices) {
        notices.forEach(notice -> io.println("[NOTIFICATION] " + notice.message()));
    }

    private void printJourney(BookingJourney journey) {
        io.println("PNR        : " + journey.pnr() + "   Status: " + journey.booking().status());
        io.println("Train      : " + journey.trainNumber() + " " + journey.trainName() + "   Class: " + journey.classCode());
        io.println("From       : " + journey.source().displayName() + "  dep " + DisplayFormats.dateTime(journey.departure()));
        io.println("To         : " + journey.destination().displayName() + "  arr " + DisplayFormats.dateTime(journey.arrival()));
        io.println("Booked on  : " + DisplayFormats.dateTime(journey.booking().bookingDate())
                + "   Total fare: " + DisplayFormats.money(journey.booking().totalFare()));
    }

    private List<List<String>> numberedTravellers(List<Traveller> travellers) {
        return IntStream.range(0, travellers.size())
                .mapToObj(index -> travellerRow(index + 1, travellers.get(index)))
                .toList();
    }

    private List<String> travellerRow(int number, Traveller traveller) {
        return List.of(String.valueOf(number), traveller.name(), String.valueOf(traveller.age()),
                traveller.gender().name(), traveller.statusText(), DisplayFormats.money(traveller.fare()));
    }

    private List<String> paymentRow(PaymentTransaction payment) {
        return List.of(DisplayFormats.dateTime(payment.transactionDate()), payment.type().name(),
                DisplayFormats.money(payment.amount()), DisplayFormats.money(payment.cancellationCharge()),
                payment.remarks());
    }

    private List<String> refundRow(TravellerRefund refund) {
        return List.of(refund.travellerName(), refund.previousStatus(), DisplayFormats.money(refund.fare()),
                DisplayFormats.money(refund.cancellationCharge()), DisplayFormats.money(refund.refundAmount()));
    }
}
