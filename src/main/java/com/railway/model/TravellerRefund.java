package com.railway.model;

import java.math.BigDecimal;

/** Refund calculated for one cancelled traveller. */
public record TravellerRefund(String travellerName, String previousStatus, BigDecimal fare,
                              BigDecimal cancellationCharge, BigDecimal refundAmount) {
}
