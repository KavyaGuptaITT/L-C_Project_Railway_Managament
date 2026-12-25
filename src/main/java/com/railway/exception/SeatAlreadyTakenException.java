package com.railway.exception;

/**
 * Raised when SQL Server's UNIQUE (ScheduleId, SeatId, HopSequence) constraint
 * rejects a reservation because another transaction took the seat first.
 * The booking engine catches it and tries the next free seat.
 */
public class SeatAlreadyTakenException extends RailwayException {

    public SeatAlreadyTakenException(int seatId, Throwable cause) {
        super("Seat " + seatId + " was taken by another booking", cause);
    }
}
