package com.railway.model;

import com.railway.model.enums.ScheduleStatus;

import java.time.LocalDate;

/** One run of a train, identified by the date it leaves its origin (TrainSchedules table). */
public record TrainSchedule(int scheduleId, int trainId, LocalDate originDepartureDate,
                            ScheduleStatus status, boolean active) {

    public boolean isOpenForBooking() {
        return active && status == ScheduleStatus.OPEN;
    }
}
