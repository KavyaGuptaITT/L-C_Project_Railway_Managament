package com.railway.model;

/** Occupancy of one class on one train run. */
public record ClassOccupancy(String classCode, int totalSeats, int confirmedTravellers,
                             int waitlistedTravellers, int seatsUsedOnBusiestHop) {

    public double occupancyPercent() {
        return totalSeats == 0 ? 0 : 100.0 * seatsUsedOnBusiestHop / totalSeats;
    }
}
