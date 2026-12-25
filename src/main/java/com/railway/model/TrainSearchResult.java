package com.railway.model;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** A train run that serves the requested source and destination on the requested date. */
public record TrainSearchResult(int scheduleId, int trainId, String trainNumber, String trainName,
                                LocalDate originDepartureDate, int sourceStationId, int destinationStationId,
                                String sourceCode, String destinationCode, JourneySegment segment,
                                LocalDateTime departure, LocalDateTime arrival, int distanceKm) {
}
