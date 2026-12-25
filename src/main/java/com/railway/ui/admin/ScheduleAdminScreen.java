package com.railway.ui.admin;

import com.railway.model.ChartOutcome;
import com.railway.model.ScheduleSummary;
import com.railway.model.UserSession;
import com.railway.service.ChartService;
import com.railway.service.ScheduleService;
import com.railway.service.validation.InputValidator;
import com.railway.ui.ConsoleIO;
import com.railway.ui.DisplayFormats;
import com.railway.ui.Menu;
import com.railway.ui.OperationCancelledException;
import com.railway.ui.Prompter;
import com.railway.ui.TablePrinter;

import java.time.LocalDate;
import java.util.List;

/** Manage Schedules and Prepare Chart. */
public class ScheduleAdminScreen {

    private final ConsoleIO io;
    private final Prompter prompter;
    private final TablePrinter table;
    private final ScheduleService scheduleService;
    private final ChartService chartService;
    private final SchedulePicker schedulePicker;

    public ScheduleAdminScreen(ConsoleIO io, Prompter prompter, TablePrinter table,
                               ScheduleService scheduleService, ChartService chartService) {
        this.io = io;
        this.prompter = prompter;
        this.table = table;
        this.scheduleService = scheduleService;
        this.chartService = chartService;
        this.schedulePicker = new SchedulePicker(prompter, scheduleService);
    }

    public void open(UserSession admin) {
        new Menu(io, "MANAGE SCHEDULES", List.of(
                new Menu.Option("List runs of a train", this::listRunsOfTrain),
                new Menu.Option("List all upcoming runs", () -> printRuns(scheduleService.listUpcomingSchedules())),
                new Menu.Option("Add runs for a date range", () -> addRuns(admin)),
                new Menu.Option("Cancel a run (no active bookings)", () -> cancelRun(admin))),
                "Back").run();
    }

    public void prepareChart(UserSession admin) {
        ScheduleSummary run = schedulePicker.pickUpcoming();
        io.println("Preparing the chart closes bookings and cancels every waiting-list traveller with a full refund.");
        if (!prompter.confirm("Prepare chart for " + run.trainNumber() + " on " + DisplayFormats.date(run.originDepartureDate()))) {
            throw new OperationCancelledException("Chart not prepared.");
        }
        ChartOutcome outcome = chartService.prepareChart(admin, run.scheduleId());
        io.println("Chart prepared. " + outcome.cancelledWaitlisted() + " waiting-list traveller(s) cancelled, "
                + DisplayFormats.money(outcome.refunded()) + " refunded.");
    }

    private void listRunsOfTrain() {
        printRuns(scheduleService.listSchedules(prompter.text("Train number", InputValidator::trainNumber)));
    }

    private void addRuns(UserSession admin) {
        String trainNumber = prompter.text("Train number", InputValidator::trainNumber);
        LocalDate first = prompter.date("First departure date from origin");
        LocalDate last = prompter.date("Last departure date from origin");
        int created = scheduleService.addSchedules(admin, trainNumber, first, last);
        io.println(created + " run(s) added. Dates that already had a run, or have already departed, were skipped.");
    }

    private void cancelRun(UserSession admin) {
        ScheduleSummary run = schedulePicker.pickUpcoming();
        if (prompter.confirm("Cancel the run of " + run.trainNumber() + " on " + DisplayFormats.date(run.originDepartureDate()))) {
            scheduleService.cancelSchedule(admin, run.scheduleId());
            io.println("Run cancelled.");
        }
    }

    private void printRuns(List<ScheduleSummary> runs) {
        table.print(List.of("Id", "Train", "Name", "Origin date", "Status", "Active travellers"),
                runs.stream().map(run -> List.of(String.valueOf(run.scheduleId()), run.trainNumber(), run.trainName(),
                        DisplayFormats.date(run.originDepartureDate()), run.status().name(),
                        String.valueOf(run.activeTravellers()))).toList());
    }
}
