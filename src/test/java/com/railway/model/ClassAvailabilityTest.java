package com.railway.model;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClassAvailabilityTest {

    private static final FareBreakdown FARE = new FareBreakdown(BigDecimal.ONE, BigDecimal.ONE, BigDecimal.ZERO,
            BigDecimal.TEN);

    @Test
    void freeSeatsAreShownAsAvailable() {
        assertEquals("AVAILABLE 3", availability(3, 0, 10).statusText());
    }

    @Test
    void fullClassShowsNextWaitlistNumber() {
        assertEquals("WL 5", availability(0, 4, 10).statusText());
    }

    @Test
    void fullWaitlistIsNotAvailable() {
        assertEquals("NOT AVAILABLE", availability(0, 10, 10).statusText());
    }

    @Test
    void travellersFitWhenSeatsPlusWaitlistPlacesSuffice() {
        assertTrue(availability(2, 9, 10).canAccommodate(3));
        assertFalse(availability(2, 9, 10).canAccommodate(4));
    }

    private ClassAvailability availability(int freeSeats, int waitlisted, int waitlistLimit) {
        return new ClassAvailability(1, "SL", "Sleeper", 8, freeSeats, waitlisted, waitlistLimit, FARE);
    }
}
