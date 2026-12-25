package com.railway.service;

import com.railway.model.FareBreakdown;
import com.railway.model.FareRule;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FareCalculatorTest {

    private final FareCalculator calculator = new FareCalculator();

    @Test
    void addsReservationChargeAndTaxToDistanceFare() {
        FareRule acThreeTier = new FareRule("3A", "AC 3 Tier", new BigDecimal("1.60"), new BigDecimal("40.00"),
                new BigDecimal("5.00"));

        FareBreakdown fare = calculator.calculate(acThreeTier, 313);

        assertEquals(new BigDecimal("500.80"), fare.baseFare());
        assertEquals(new BigDecimal("40.00"), fare.reservationCharge());
        assertEquals(new BigDecimal("27.04"), fare.tax());
        assertEquals(new BigDecimal("567.84"), fare.total());
    }

    @Test
    void roundsTaxHalfUpToTwoDecimals() {
        FareRule rule = new FareRule("CC", "Chair Car", new BigDecimal("1.30"), new BigDecimal("40.00"),
                new BigDecimal("5.00"));

        FareBreakdown fare = calculator.calculate(rule, 195);

        assertEquals(new BigDecimal("14.68"), fare.tax());
        assertEquals(new BigDecimal("308.18"), fare.total());
    }

    @Test
    void zeroTaxLeavesSubtotalUnchanged() {
        FareRule sleeper = new FareRule("SL", "Sleeper", new BigDecimal("0.60"), new BigDecimal("20.00"), BigDecimal.ZERO);

        assertEquals(new BigDecimal("137.00"), calculator.calculate(sleeper, 195).total());
    }
}
