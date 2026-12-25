package com.railway.service;

import com.railway.model.enums.BookingStatus;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.railway.model.enums.PassengerStatus.CANCELLED;
import static com.railway.model.enums.PassengerStatus.CONFIRMED;
import static com.railway.model.enums.PassengerStatus.WAITLISTED;
import static org.junit.jupiter.api.Assertions.assertEquals;

class BookingStatusResolverTest {

    private final BookingStatusResolver resolver = new BookingStatusResolver();

    @Test
    void anyConfirmedTravellerMakesBookingConfirmed() {
        assertEquals(BookingStatus.CONFIRMED, resolver.resolve(List.of(CONFIRMED, WAITLISTED)));
    }

    @Test
    void onlyWaitlistedTravellersMakeBookingWaitlisted() {
        assertEquals(BookingStatus.WAITLISTED, resolver.resolve(List.of(WAITLISTED, WAITLISTED)));
    }

    @Test
    void someCancelledTravellersMakeBookingPartiallyCancelled() {
        assertEquals(BookingStatus.PARTIALLY_CANCELLED, resolver.resolve(List.of(CONFIRMED, CANCELLED)));
    }

    @Test
    void allCancelledTravellersMakeBookingCancelled() {
        assertEquals(BookingStatus.CANCELLED, resolver.resolve(List.of(CANCELLED, CANCELLED)));
    }
}
