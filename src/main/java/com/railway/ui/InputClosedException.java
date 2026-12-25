package com.railway.ui;

/** Standard input reached its end (e.g. Ctrl+Z / Ctrl+D); the application shuts down. */
public class InputClosedException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public InputClosedException() {
        super("Input stream closed.");
    }
}
