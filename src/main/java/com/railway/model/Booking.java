package com.railway.model;

import com.railway.model.enums.BookingStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** One reservation, identified by its PNR (Bookings table). */
public record Booking(int bookingId, String pnr, int userId, int scheduleId, int travelClassId,
                      int sourceStationId, int destinationStationId, LocalDate journeyDate,
                      LocalDateTime bookingDate, BigDecimal totalFare, BookingStatus status) {
}
