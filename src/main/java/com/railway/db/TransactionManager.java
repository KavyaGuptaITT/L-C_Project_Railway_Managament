package com.railway.db;

import com.railway.exception.DataAccessException;

import java.sql.Connection;
import java.sql.SQLException;

/**
 * Owns connection and transaction handling so services contain only business logic.
 *
 * <p>{@link #inTransaction} opens one connection, turns auto-commit off, runs the
 * work, commits on success, rolls back on any failure and restores auto-commit.
 * Every DAO called inside the work receives the same connection, so they form a
 * single atomic SQL Server transaction.</p>
 */
public class TransactionManager {

    private static final int MAX_DEADLOCK_ATTEMPTS = 3;

    private final ConnectionProvider connectionProvider;

    public TransactionManager(ConnectionProvider connectionProvider) {
        this.connectionProvider = connectionProvider;
    }

    /** Runs read-only work with auto-commit on. */
    public <T> T withConnection(SqlWork<T> work) {
        try (Connection connection = connectionProvider.openConnection()) {
            return work.execute(connection);
        } catch (SQLException e) {
            throw new DataAccessException("Database read failed: " + e.getMessage(), e);
        }
    }

    /**
     * Runs work as one transaction. If SQL Server picks this transaction as a
     * deadlock victim, the whole unit is retried a limited number of times.
     */
    public <T> T inTransaction(SqlWork<T> work) {
        for (int attempt = 1; ; attempt++) {
            try {
                return runOnce(work);
            } catch (RuntimeException e) {
                if (!SqlErrors.isDeadlock(e) || attempt == MAX_DEADLOCK_ATTEMPTS) {
                    throw e;
                }
            }
        }
    }

    /** Same as {@link #inTransaction} for work that produces no result. */
    public void runInTransaction(SqlAction action) {
        inTransaction(connection -> {
            action.execute(connection);
            return Boolean.TRUE;
        });
    }

    private <T> T runOnce(SqlWork<T> work) {
        try (Connection connection = connectionProvider.openConnection()) {
            return runInsideTransaction(connection, work);
        } catch (SQLException e) {
            throw new DataAccessException("Could not open or close a transaction: " + e.getMessage(), e);
        }
    }

    private <T> T runInsideTransaction(Connection connection, SqlWork<T> work) throws SQLException {
        boolean previousAutoCommit = connection.getAutoCommit();
        connection.setAutoCommit(false);
        try {
            T result = work.execute(connection);
            connection.commit();
            return result;
        } catch (SQLException e) {
            rollbackQuietly(connection);
            throw new DataAccessException("Database operation failed and was rolled back: " + e.getMessage(), e);
        } catch (RuntimeException e) {
            rollbackQuietly(connection);
            throw e;
        } finally {
            connection.setAutoCommit(previousAutoCommit);
        }
    }

    private void rollbackQuietly(Connection connection) {
        try {
            connection.rollback();
        } catch (SQLException ignored) {
            // the original failure is more useful to the caller than the rollback failure
        }
    }
}
