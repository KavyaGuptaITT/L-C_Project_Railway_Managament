package com.railway.model;

import com.railway.model.enums.BookingStatus;

import java.math.BigDecimal;
import java.util.List;

/** Result of a cancellation: refunds, the booking's new status and any waiting-list promotions. */
public record CancellationOutcome(String pnr, List<TravellerRefund> refunds, BookingStatus newStatus,
                                  List<PromotionNotice> promotions) {

    public CancellationOutcome {
        refunds = List.copyOf(refunds);
        promotions = List.copyOf(promotions);
    }

    public BigDecimal totalRefund() {
        return refunds.stream().map(TravellerRefund::refundAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
