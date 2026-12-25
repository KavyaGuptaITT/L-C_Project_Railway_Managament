package com.railway.service;

import com.railway.exception.BusinessRuleException;
import com.railway.model.CancellationRule;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.util.List;

/**
 * Decides the cancellation charge from the configured tiers and the time left
 * before the train leaves the traveller's boarding station.
 */
public class CancellationPolicy {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final double MINUTES_PER_HOUR = 60.0;

    public BigDecimal chargeFor(BigDecimal fare, Duration timeBeforeDeparture, List<CancellationRule> rules) {
        CancellationRule rule = applicableRule(timeBeforeDeparture, rules);
        return fare.multiply(rule.chargePercent()).divide(HUNDRED, 2, RoundingMode.HALF_UP);
    }

    public CancellationRule applicableRule(Duration timeBeforeDeparture, List<CancellationRule> rules) {
        if (timeBeforeDeparture.isNegative() || timeBeforeDeparture.isZero()) {
            throw new BusinessRuleException("Cancellation is not allowed after the train has left the boarding station.");
        }
        double hoursLeft = timeBeforeDeparture.toMinutes() / MINUTES_PER_HOUR;
        return rules.stream()
                .filter(rule -> rule.appliesTo(hoursLeft))
                .findFirst()
                .orElseThrow(() -> new BusinessRuleException(
                        "No cancellation rule covers " + String.format("%.1f", hoursLeft)
                                + " hours before departure. Ask an administrator to configure the tiers."));
    }
}
