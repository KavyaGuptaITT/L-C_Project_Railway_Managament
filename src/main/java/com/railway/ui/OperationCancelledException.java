package com.railway.ui;

/**
 * Thrown when the user enters 0 at a prompt or runs out of attempts.
 * The menu that started the operation catches it and shows the menu again.
 */
public class OperationCancelledException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public OperationCancelledException(String message) {
        super(message);
    }
}
