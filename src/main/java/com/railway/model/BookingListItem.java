package com.railway.model;

import com.railway.model.enums.BookingStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** One line of an administrator's booking list. */
public record BookingListItem(String pnr, String bookedBy, String classCode, String sourceCode,
                              String destinationCode, int travellerCount, BigDecimal totalFare,
                              BookingStatus status, LocalDateTime bookingDate) {
}
