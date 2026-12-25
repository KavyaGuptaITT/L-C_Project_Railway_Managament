package com.railway.model;

import java.math.BigDecimal;

/** Pricing for one travel class (FareRules table). */
public record FareRule(String classCode, String className, BigDecimal ratePerKm,
                       BigDecimal reservationCharge, BigDecimal taxPercent) {
}
