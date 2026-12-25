package com.railway.model;

import com.railway.model.enums.PaymentType;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

/** A simulated payment or refund (PaymentTransactions table). */
public record PaymentTransaction(int transactionId, int bookingId, Optional<Integer> travellerId,
                                 PaymentType type, BigDecimal amount, BigDecimal cancellationCharge,
                                 LocalDateTime transactionDate, String remarks) {
}
