package com.railway.ui.admin;

import com.railway.model.ClassOccupancy;
import com.railway.model.ScheduleSummary;
import com.railway.model.UserSession;
import com.railway.service.BookingQueryService;
import com.railway.service.ReportService;
import com.railway.service.ScheduleService;
import com.railway.service.validation.InputValidator;
import com.railway.ui.BookingPrinter;
import com.railway.ui.ConsoleIO;
import com.railway.ui.DisplayFormats;
import com.railway.ui.Menu;
import com.railway.ui.Prompter;
import com.railway.ui.TablePrinter;

import java.util.List;

/** View Bookings & Occupancy. */
public class BookingAdminScreen {

    private final ConsoleIO io;
    private final Prompter prompter;
    private final TablePrinter table;
    private final BookingQueryService queryService;
    private final ReportService reportService;
    private final BookingPrinter printer;
    private final SchedulePicker schedulePicker;

    public BookingAdminScreen(ConsoleIO io, Prompter prompter, TablePrinter table, BookingQueryService queryService,
                              ReportService reportService, ScheduleService scheduleService, BookingPrinter printer) {
        this.io = io;
        this.prompter = prompter;
        this.table = table;
        this.queryService = queryService;
        this.reportService = reportService;
        this.printer = printer;
        this.schedulePicker = new SchedulePicker(prompter, scheduleService);
    }

    public void open(UserSession admin) {
        new Menu(io, "BOOKINGS & OCCUPANCY", List.of(
                new Menu.Option("Bookings of a train run", this::listBookings),
                new Menu.Option("Occupancy of a train run", this::showOccupancy),
                new Menu.Option("Look up any PNR", () -> lookUpPnr(admin))),
                "Back").run();
    }

    private void listBookings() {
        ScheduleSummary run = schedulePicker.pickUpcoming();
        table.print(List.of("PNR", "Booked by", "Class", "From", "To", "Travellers", "Fare", "Status", "Booked on"),
                queryService.bookingsForSchedule(run.scheduleId()).stream().map(item -> List.of(item.pnr(),
                        item.bookedBy(), item.classCode(), item.sourceCode(), item.destinationCode(),
                        String.valueOf(item.travellerCount()), DisplayFormats.money(item.totalFare()),
                        item.status().name(), DisplayFormats.dateTime(item.bookingDate()))).toList());
    }

    private void showOccupancy() {
        ScheduleSummary run = schedulePicker.pickUpcoming();
        io.println(SchedulePicker.describe(run));
        printOccupancy(reportService.occupancy(run.scheduleId()));
    }

    private void printOccupancy(List<ClassOccupancy> lines) {
        table.print(List.of("Class", "Seats", "Confirmed", "Waitlisted", "Seats used (busiest hop)", "Occupancy"),
                lines.stream().map(line -> List.of(line.classCode(), String.valueOf(line.totalSeats()),
                        String.valueOf(line.confirmedTravellers()), String.valueOf(line.waitlistedTravellers()),
                        String.valueOf(line.seatsUsedOnBusiestHop()),
                        String.format("%.1f%%", line.occupancyPercent()))).toList());
    }

    private void lookUpPnr(UserSession admin) {
        printer.printDetails(queryService.getByPnr(admin, prompter.text("PNR", InputValidator::pnr)));
    }
}
