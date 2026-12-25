package com.railway.model;

import java.time.LocalTime;
import java.util.Optional;

/**
 * A stop to append to a train's route. {@code previousStopDeparture} is needed only
 * when the current final stop has no departure time yet.
 */
public record NewRouteStop(String trainNumber, String stationCode, int distanceFromOriginKm,
                           Optional<LocalTime> arrivalTime, Optional<LocalTime> departureTime, int dayOffset,
                           Optional<LocalTime> previousStopDeparture) {
}
