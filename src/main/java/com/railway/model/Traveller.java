package com.railway.model;

import com.railway.model.enums.Gender;
import com.railway.model.enums.PassengerStatus;

import java.math.BigDecimal;
import java.util.Optional;

/**
 * A person travelling on a PNR (BookingPassengers table). Travellers are
 * independent of user accounts, so a user can book for family members.
 */
public record Traveller(int travellerId, int bookingId, String name, int age, Gender gender,
                        PassengerStatus status, Optional<Integer> waitlistNumber, Optional<Seat> seat,
                        BigDecimal fare) {

    public boolean isConfirmed() {
        return status == PassengerStatus.CONFIRMED;
    }

    public boolean isWaitlisted() {
        return status == PassengerStatus.WAITLISTED;
    }

    public boolean isCancelled() {
        return status == PassengerStatus.CANCELLED;
    }

    /** "CONFIRMED S1-4 LOWER", "WL 3" or "CANCELLED". */
    public String statusText() {
        if (isConfirmed()) {
            return "CONFIRMED " + seat.map(Seat::label).orElse("");
        }
        if (isWaitlisted()) {
            return "WL " + waitlistNumber.orElse(0);
        }
        return "CANCELLED";
    }
}
