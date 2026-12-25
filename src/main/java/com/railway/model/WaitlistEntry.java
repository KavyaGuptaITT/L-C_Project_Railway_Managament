package com.railway.model;

import java.math.BigDecimal;

/** A waiting-list traveller with the segment they asked for, in priority order. */
public record WaitlistEntry(int travellerId, int bookingId, String pnr, String travellerName,
                            int waitlistNumber, JourneySegment segment, BigDecimal fare) {
}
