package com.railway.service;

import com.railway.exception.SeatAlreadyTakenException;
import com.railway.model.Seat;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Savepoint;
import java.util.Deque;
import java.util.Optional;

/**
 * Claims the first seat from a list of candidates that is still free.
 *
 * <p>Each attempt runs behind a savepoint. If SQL Server's per-hop UNIQUE constraint
 * shows another transaction took the seat first, only that attempt is rolled back
 * and the next candidate is tried. When no candidate is left the result is empty and
 * the caller puts the traveller on the waiting list.</p>
 */
public class SeatAllocator {

    /** Writes the rows that give one traveller one seat. */
    @FunctionalInterface
    public interface SeatClaim {
        void claim(Seat seat) throws SQLException;
    }

    public Optional<Seat> claimFirstFree(Connection connection, Deque<Seat> candidates, SeatClaim claim)
            throws SQLException {
        while (!candidates.isEmpty()) {
            Seat seat = candidates.poll();
            if (tryClaim(connection, seat, claim)) {
                return Optional.of(seat);
            }
        }
        return Optional.empty();
    }

    private boolean tryClaim(Connection connection, Seat seat, SeatClaim claim) throws SQLException {
        Savepoint beforeAttempt = connection.setSavepoint();
        try {
            claim.claim(seat);
            return true;
        } catch (SeatAlreadyTakenException e) {
            connection.rollback(beforeAttempt);
            return false;
        }
    }
}
