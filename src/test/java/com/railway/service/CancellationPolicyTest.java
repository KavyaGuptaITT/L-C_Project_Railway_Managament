package com.railway.service;

import com.railway.exception.BusinessRuleException;
import com.railway.model.CancellationRule;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CancellationPolicyTest {

    private static final BigDecimal FARE = new BigDecimal("1000.00");
    private static final List<CancellationRule> DEFAULT_TIERS = List.of(
            new CancellationRule(1, 24, Optional.empty(), new BigDecimal("10.00")),
            new CancellationRule(2, 0, Optional.of(24), new BigDecimal("50.00")));

    private final CancellationPolicy policy = new CancellationPolicy();

    @Test
    void moreThan24HoursBeforeDepartureCosts10Percent() {
        assertEquals(new BigDecimal("100.00"), policy.chargeFor(FARE, Duration.ofHours(30), DEFAULT_TIERS));
    }

    @Test
    void exactly24HoursBeforeDepartureCosts50Percent() {
        assertEquals(new BigDecimal("500.00"), policy.chargeFor(FARE, Duration.ofHours(24), DEFAULT_TIERS));
    }

    @Test
    void oneMinuteOver24HoursStillCosts10Percent() {
        assertEquals(new BigDecimal("100.00"),
                policy.chargeFor(FARE, Duration.ofHours(24).plusMinutes(1), DEFAULT_TIERS));
    }

    @Test
    void fewMinutesBeforeDepartureCosts50Percent() {
        assertEquals(new BigDecimal("500.00"), policy.chargeFor(FARE, Duration.ofMinutes(5), DEFAULT_TIERS));
    }

    @Test
    void cancellationAfterDepartureIsRejected() {
        assertThrows(BusinessRuleException.class,
                () -> policy.chargeFor(FARE, Duration.ofMinutes(-1), DEFAULT_TIERS));
    }

    @Test
    void missingTierIsReportedInsteadOfGuessing() {
        List<CancellationRule> onlyLongRange = List.of(DEFAULT_TIERS.get(0));

        assertThrows(BusinessRuleException.class,
                () -> policy.chargeFor(FARE, Duration.ofHours(2), onlyLongRange));
    }

    @Test
    void chargeIsRoundedHalfUp() {
        assertEquals(new BigDecimal("56.79"),
                policy.chargeFor(new BigDecimal("567.85"), Duration.ofHours(48), DEFAULT_TIERS));
    }
}
