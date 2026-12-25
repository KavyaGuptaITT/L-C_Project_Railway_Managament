package com.railway.model;

import com.railway.model.enums.BerthType;

/** A physical seat or berth (Seats table). */
public record Seat(int seatId, int travelClassId, String coachNumber, int seatNumber, BerthType berthType) {

    public String label() {
        return coachNumber + "-" + seatNumber + " " + berthType;
    }
}
