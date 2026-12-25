package com.railway.model;

import com.railway.model.enums.ScheduleStatus;

import java.time.LocalDate;

/** A train run with the train's number and name, for listings. */
public record ScheduleSummary(int scheduleId, String trainNumber, String trainName,
                              LocalDate originDepartureDate, ScheduleStatus status, int activeTravellers) {
}
