package com.railway.model;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Totals for bookings made within a date range. */
public record BookingSummary(LocalDate from, LocalDate to, int totalBookings, int confirmedBookings,
                             int waitlistedBookings, int partiallyCancelledBookings, int cancelledBookings,
                             int confirmedTravellers, int waitlistedTravellers, int cancelledTravellers,
                             BigDecimal amountCollected, BigDecimal amountRefunded, BigDecimal cancellationCharges) {
}
