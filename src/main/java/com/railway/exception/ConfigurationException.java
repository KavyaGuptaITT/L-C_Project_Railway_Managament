package com.railway.exception;

/** Raised when config.properties / environment settings are missing or invalid. */
public class ConfigurationException extends RailwayException {

    public ConfigurationException(String message) {
        super(message);
    }

    public ConfigurationException(String message, Throwable cause) {
        super(message, cause);
    }
}
