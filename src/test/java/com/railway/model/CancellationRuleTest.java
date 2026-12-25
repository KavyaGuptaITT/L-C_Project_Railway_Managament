package com.railway.model;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CancellationRuleTest {

    private final CancellationRule within24Hours = new CancellationRule(1, 0, Optional.of(24), BigDecimal.TEN);
    private final CancellationRule beyond24Hours = new CancellationRule(2, 24, Optional.empty(), BigDecimal.ONE);

    @Test
    void adjacentTiersDoNotOverlap() {
        assertFalse(within24Hours.overlaps(beyond24Hours));
    }

    @Test
    void tiersSharingHoursOverlap() {
        CancellationRule twelveToFortyEight = new CancellationRule(3, 12, Optional.of(48), BigDecimal.TEN);

        assertTrue(twelveToFortyEight.overlaps(within24Hours));
        assertTrue(twelveToFortyEight.overlaps(beyond24Hours));
    }

    @Test
    void upperBoundIsInclusiveAndLowerBoundExclusive() {
        assertTrue(within24Hours.appliesTo(24.0));
        assertFalse(within24Hours.appliesTo(0.0));
        assertFalse(beyond24Hours.appliesTo(24.0));
    }
}
