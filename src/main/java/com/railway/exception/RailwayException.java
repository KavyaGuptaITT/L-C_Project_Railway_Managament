package com.railway.exception;

/** Base class for all application exceptions; unchecked so layers stay clean. */
public class RailwayException extends RuntimeException {

    public RailwayException(String message) {
        super(message);
    }

    public RailwayException(String message, Throwable cause) {
        super(message, cause);
    }
}
