package com.railway.service;

import com.railway.model.FareBreakdown;
import com.railway.model.FareRule;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Fare per traveller = distance x rate per km + reservation charge, plus tax on that subtotal.
 * Every amount is rounded to 2 decimal places (half-up), matching DECIMAL(10,2).
 */
public class FareCalculator {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    public FareBreakdown calculate(FareRule rule, int distanceKm) {
        BigDecimal baseFare = rounded(rule.ratePerKm().multiply(BigDecimal.valueOf(distanceKm)));
        BigDecimal subtotal = baseFare.add(rule.reservationCharge());
        BigDecimal tax = rounded(subtotal.multiply(rule.taxPercent()).divide(HUNDRED));
        return new FareBreakdown(baseFare, rounded(rule.reservationCharge()), tax, rounded(subtotal.add(tax)));
    }

    private BigDecimal rounded(BigDecimal amount) {
        return amount.setScale(2, RoundingMode.HALF_UP);
    }
}
