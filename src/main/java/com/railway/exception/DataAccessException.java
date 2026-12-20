package com.railway.exception;

/** Wraps SQLExceptions raised by the DAO layer. */
public class DataAccessException extends RailwayException {

    public DataAccessException(String message, Throwable cause) {
        super(message, cause);
    }
}
