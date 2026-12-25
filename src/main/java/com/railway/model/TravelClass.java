package com.railway.model;

/** A class offered on a train with its waiting-list limit (TravelClasses table). */
public record TravelClass(int travelClassId, int trainId, String classCode, String className,
                          int waitlistLimit, int seatCount, boolean active) {
}
