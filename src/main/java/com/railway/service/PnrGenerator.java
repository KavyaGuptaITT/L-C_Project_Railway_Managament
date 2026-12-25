package com.railway.service;

import java.security.SecureRandom;
import java.util.Random;

/**
 * Generates random 10-digit PNRs. Uniqueness is guaranteed by the database's
 * UNIQUE constraint; the booking service generates a new PNR on collision.
 */
public class PnrGenerator {

    private static final int PNR_LENGTH = 10;

    private final Random random;

    public PnrGenerator() {
        this(new SecureRandom());
    }

    PnrGenerator(Random random) {
        this.random = random;
    }

    public String nextPnr() {
        StringBuilder pnr = new StringBuilder(PNR_LENGTH);
        pnr.append(1 + random.nextInt(9));
        while (pnr.length() < PNR_LENGTH) {
            pnr.append(random.nextInt(10));
        }
        return pnr.toString();
    }
}
