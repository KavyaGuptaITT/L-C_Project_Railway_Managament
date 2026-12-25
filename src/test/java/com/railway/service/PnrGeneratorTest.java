package com.railway.service;

import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertTrue;

class PnrGeneratorTest {

    @RepeatedTest(20)
    void pnrIsTenDigitsWithoutLeadingZero() {
        String pnr = new PnrGenerator().nextPnr();

        assertTrue(pnr.matches("[1-9][0-9]{9}"), "unexpected PNR " + pnr);
    }

    @Test
    void generatedPnrsAreVeryRarelyRepeated() {
        PnrGenerator generator = new PnrGenerator(new Random(42));
        Set<String> pnrs = new HashSet<>();
        for (int i = 0; i < 10_000; i++) {
            pnrs.add(generator.nextPnr());
        }

        assertTrue(pnrs.size() > 9_990);
    }
}
