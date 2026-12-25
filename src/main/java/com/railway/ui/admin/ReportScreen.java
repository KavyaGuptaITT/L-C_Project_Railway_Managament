package com.railway.ui.admin;

import com.railway.model.BookingSummary;
import com.railway.service.ReportService;
import com.railway.ui.ConsoleIO;
import com.railway.ui.DisplayFormats;
import com.railway.ui.Prompter;
import com.railway.ui.TablePrinter;

import java.time.LocalDate;
import java.util.List;

/** Reports (booking and revenue summary) and the audit log. */
public class ReportScreen {

    private final ConsoleIO io;
    private final Prompter prompter;
    private final TablePrinter table;
    private final ReportService reportService;

    public ReportScreen(ConsoleIO io, Prompter prompter, TablePrinter table, ReportService reportService) {
        this.io = io;
        this.prompter = prompter;
        this.table = table;
        this.reportService = reportService;
    }

    public void showBookingSummary() {
        LocalDate from = prompter.date("Bookings made from");
        LocalDate to = prompter.date("Bookings made up to");
        BookingSummary summary = reportService.bookingSummary(from, to);
        io.println("Booking summary " + DisplayFormats.date(from) + " to " + DisplayFormats.date(to));
        table.print(List.of("Measure", "Value"), List.of(
                List.of("Bookings (PNRs)", String.valueOf(summary.totalBookings())),
                List.of("  Confirmed", String.valueOf(summary.confirmedBookings())),
                List.of("  Waitlisted", String.valueOf(summary.waitlistedBookings())),
                List.of("  Partially cancelled", String.valueOf(summary.partiallyCancelledBookings())),
                List.of("  Cancelled", String.valueOf(summary.cancelledBookings())),
                List.of("Travellers confirmed", String.valueOf(summary.confirmedTravellers())),
                List.of("Travellers waitlisted", String.valueOf(summary.waitlistedTravellers())),
                List.of("Travellers cancelled", String.valueOf(summary.cancelledTravellers())),
                List.of("Amount collected", DisplayFormats.money(summary.amountCollected())),
                List.of("Amount refunded", DisplayFormats.money(summary.amountRefunded())),
                List.of("Cancellation charges kept", DisplayFormats.money(summary.cancellationCharges())),
                List.of("Net revenue", DisplayFormats.money(summary.amountCollected().subtract(summary.amountRefunded())))));
    }

    public void showAuditLog() {
        int limit = prompter.number("How many recent entries", 1, 200);
        table.print(List.of("When", "Who", "Action", "Entity", "Id", "Details"),
                reportService.auditTrail(limit).stream().map(entry -> List.of(
                        DisplayFormats.dateTime(entry.createdAt()), entry.actor(), entry.action(),
                        entry.entityName(), entry.entityId(), entry.details())).toList());
    }
}
