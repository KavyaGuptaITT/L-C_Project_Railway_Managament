package com.railway.ui.admin;

import com.railway.model.ScheduleSummary;
import com.railway.service.ScheduleService;
import com.railway.ui.DisplayFormats;
import com.railway.ui.Prompter;

/** Lets the administrator pick one upcoming train run from a numbered list. */
class SchedulePicker {

    private final Prompter prompter;
    private final ScheduleService scheduleService;

    SchedulePicker(Prompter prompter, ScheduleService scheduleService) {
        this.prompter = prompter;
        this.scheduleService = scheduleService;
    }

    ScheduleSummary pickUpcoming() {
        return prompter.choose("Select a train run:", scheduleService.listUpcomingSchedules(), SchedulePicker::describe);
    }

    static String describe(ScheduleSummary run) {
        return run.trainNumber() + " " + run.trainName() + " | " + DisplayFormats.date(run.originDepartureDate())
                + " | " + run.status() + " | " + run.activeTravellers() + " active traveller(s)";
    }
}
