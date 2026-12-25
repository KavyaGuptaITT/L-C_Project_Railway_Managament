package com.railway.model;

import java.time.LocalDateTime;

/** A booking with the train, class, stations and times of its journey. */
public record BookingJourney(Booking booking, String trainNumber, String trainName, String classCode,
                             Station source, Station destination, JourneySegment segment,
                             LocalDateTime departure, LocalDateTime arrival) {

    public String pnr() {
        return booking.pnr();
    }
}
