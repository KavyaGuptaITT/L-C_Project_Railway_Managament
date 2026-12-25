package com.railway.exception;

/**
 * Base class for all application exceptions. Unchecked, so intermediate
 * layers are not forced to declare or wrap errors they cannot handle.
 */
public class RailwayException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public RailwayException(String message) {
        super(message);
    }

    public RailwayException(String message, Throwable cause) {
        super(message, cause);
    }
}
