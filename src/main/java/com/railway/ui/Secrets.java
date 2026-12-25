package com.railway.ui;

import com.railway.exception.ValidationException;

import java.util.Arrays;

/**
 * Handling of typed passwords. Passwords are read into {@code char[]} rather than String so they
 * can be overwritten as soon as they are no longer needed, instead of lingering in memory.
 */
public final class Secrets {

    private Secrets() {
    }

    public static void wipe(char[]... secrets) {
        for (char[] secret : secrets) {
            Arrays.fill(secret, '\0');
        }
    }

    /** Checks that a repeated password matches the first entry, then wipes the repetition. */
    public static void requireSame(char[] expected, char[] repeated) {
        try {
            if (!Arrays.equals(expected, repeated)) {
                throw new ValidationException("The passwords do not match.");
            }
        } finally {
            wipe(repeated);
        }
    }
}
