package com.railway.db;

import java.sql.SQLException;

/** Recognises the SQL Server error codes the application reacts to. */
public final class SqlErrors {

    private static final int UNIQUE_CONSTRAINT_VIOLATION = 2627;
    private static final int UNIQUE_INDEX_VIOLATION = 2601;
    private static final int DEADLOCK_VICTIM = 1205;

    private SqlErrors() {
    }

    public static boolean isUniqueViolation(SQLException e, String constraintName) {
        boolean uniqueError = e.getErrorCode() == UNIQUE_CONSTRAINT_VIOLATION
                || e.getErrorCode() == UNIQUE_INDEX_VIOLATION;
        return uniqueError && messageMentions(e, constraintName);
    }

    public static boolean isDeadlock(Throwable error) {
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            if (cause instanceof SQLException sqlError && sqlError.getErrorCode() == DEADLOCK_VICTIM) {
                return true;
            }
        }
        return false;
    }

    private static boolean messageMentions(SQLException e, String text) {
        return e.getMessage() != null && e.getMessage().contains(text);
    }
}
