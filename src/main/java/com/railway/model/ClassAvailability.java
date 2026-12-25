package com.railway.model;

/** Seats and waiting list of one class for one journey segment. */
public record ClassAvailability(int travelClassId, String classCode, String className, int totalSeats,
                                int freeSeats, int waitlistCount, int waitlistLimit, FareBreakdown fare) {

    public int remainingWaitlistSlots() {
        return Math.max(0, waitlistLimit - waitlistCount);
    }

    /** True if every traveller gets either a seat or a waiting-list slot. */
    public boolean canAccommodate(int travellerCount) {
        return travellerCount <= freeSeats + remainingWaitlistSlots();
    }

    /** "AVAILABLE 12", "WL 4" or "NOT AVAILABLE". */
    public String statusText() {
        if (freeSeats > 0) {
            return "AVAILABLE " + freeSeats;
        }
        if (remainingWaitlistSlots() > 0) {
            return "WL " + (waitlistCount + 1);
        }
        return "NOT AVAILABLE";
    }
}
