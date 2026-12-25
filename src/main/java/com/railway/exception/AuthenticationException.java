package com.railway.exception;

/** Raised when login credentials are wrong or the account is inactive. */
public class AuthenticationException extends RailwayException {

    public AuthenticationException(String message) {
        super(message);
    }
}
