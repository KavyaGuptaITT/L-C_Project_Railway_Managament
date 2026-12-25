package com.railway.model;

import java.util.List;

/** Everything needed to create a booking. */
public record BookingRequest(int userId, int scheduleId, int travelClassId,
                             int sourceStationId, int destinationStationId,
                             List<TravellerDetails> travellers) {

    public BookingRequest {
        travellers = List.copyOf(travellers);
    }
}
