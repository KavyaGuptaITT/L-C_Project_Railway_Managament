package com.railway.model;

import com.railway.exception.ValidationException;

/**
 * The part of a route a traveller rides, by stop sequence. Hop n is the stretch
 * between stop n and stop n + 1, so a journey from stop 1 to stop 4 covers hops 1, 2 and 3.
 */
public record JourneySegment(int fromStop, int toStop) {

    public JourneySegment {
        if (fromStop < 1 || toStop <= fromStop) {
            throw new ValidationException("The source station must come before the destination on the route.");
        }
    }

    public int firstHop() {
        return fromStop;
    }

    public int lastHop() {
        return toStop - 1;
    }

    public int hopCount() {
        return toStop - fromStop;
    }
}
