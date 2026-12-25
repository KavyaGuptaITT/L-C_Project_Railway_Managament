package com.railway.exception;

/**
 * Raised when a request is well-formed but breaks a business rule,
 * for example cancelling after departure or exceeding the waiting-list limit.
 */
public class BusinessRuleException extends RailwayException {

    public BusinessRuleException(String message) {
        super(message);
    }
}
