package com.railway.exception;

/** Raised when a requested record (train, station, PNR, ...) does not exist or is inactive. */
public class EntityNotFoundException extends RailwayException {

    public EntityNotFoundException(String message) {
        super(message);
    }
}
