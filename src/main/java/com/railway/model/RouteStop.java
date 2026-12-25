package com.railway.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Optional;

/**
 * One stop of a train route (TrainRoutes table). The origin has no arrival
 * time and the final stop has no departure time.
 */
public record RouteStop(int routeId, int trainId, int stationId, String stationCode, String stationName,
                        int stopSequence, int distanceFromOriginKm,
                        Optional<LocalTime> arrivalTime, Optional<LocalTime> departureTime, int dayOffset) {

    /** Date this stop is reached for a run that leaves its origin on {@code originDate}. */
    public LocalDate dateFor(LocalDate originDate) {
        return originDate.plusDays(dayOffset);
    }

    /** Departure moment from this stop; for the final stop the arrival moment is used. */
    public LocalDateTime departureFor(LocalDate originDate) {
        LocalTime time = departureTime.or(() -> arrivalTime).orElse(LocalTime.MIDNIGHT);
        return LocalDateTime.of(dateFor(originDate), time);
    }

    /** Arrival moment at this stop; for the origin the departure moment is used. */
    public LocalDateTime arrivalFor(LocalDate originDate) {
        LocalTime time = arrivalTime.or(() -> departureTime).orElse(LocalTime.MIDNIGHT);
        return LocalDateTime.of(dateFor(originDate), time);
    }
}
