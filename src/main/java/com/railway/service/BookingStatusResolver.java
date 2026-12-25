package com.railway.service;

import com.railway.model.enums.BookingStatus;
import com.railway.model.enums.PassengerStatus;

import java.util.Collection;

/**
 * Derives a booking's overall status from its travellers' statuses:
 * all cancelled = CANCELLED; some cancelled = PARTIALLY_CANCELLED;
 * otherwise CONFIRMED if anyone has a seat, else WAITLISTED.
 */
public class BookingStatusResolver {

    public BookingStatus resolve(Collection<PassengerStatus> travellerStatuses) {
        long cancelled = count(travellerStatuses, PassengerStatus.CANCELLED);
        if (cancelled == travellerStatuses.size()) {
            return BookingStatus.CANCELLED;
        }
        if (cancelled > 0) {
            return BookingStatus.PARTIALLY_CANCELLED;
        }
        boolean anyoneConfirmed = count(travellerStatuses, PassengerStatus.CONFIRMED) > 0;
        return anyoneConfirmed ? BookingStatus.CONFIRMED : BookingStatus.WAITLISTED;
    }

    private long count(Collection<PassengerStatus> statuses, PassengerStatus wanted) {
        return statuses.stream().filter(status -> status == wanted).count();
    }
}
