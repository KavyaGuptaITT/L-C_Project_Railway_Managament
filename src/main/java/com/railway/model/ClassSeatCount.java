package com.railway.model;

/** Raw seat and waiting-list counts of one class for one journey segment. */
public record ClassSeatCount(int travelClassId, String classCode, String className, int totalSeats,
                             int freeSeats, int waitlistCount, int waitlistLimit) {
}
