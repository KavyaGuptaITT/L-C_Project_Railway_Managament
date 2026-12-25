package com.railway.model;

import java.math.BigDecimal;

/** Fare for one traveller: base + reservation charge + tax = total. */
public record FareBreakdown(BigDecimal baseFare, BigDecimal reservationCharge, BigDecimal tax, BigDecimal total) {
}
