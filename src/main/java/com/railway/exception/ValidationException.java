package com.railway.exception;

/** Raised when user input or a business rule check fails. */
public class ValidationException extends RailwayException {

    public ValidationException(String message) {
        super(message);
    }
}
