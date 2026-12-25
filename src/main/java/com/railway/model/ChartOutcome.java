package com.railway.model;

import java.math.BigDecimal;

/** Result of closing a run's waiting list: how many travellers were cancelled and how much was refunded. */
public record ChartOutcome(int scheduleId, int cancelledWaitlisted, BigDecimal refunded) {
}
