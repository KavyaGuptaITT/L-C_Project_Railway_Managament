package com.railway.model;

import java.util.List;

/** Full PNR view: the journey plus every traveller and payment. */
public record BookingDetails(BookingJourney journey, List<Traveller> travellers, List<PaymentTransaction> payments) {

    public BookingDetails {
        travellers = List.copyOf(travellers);
        payments = List.copyOf(payments);
    }

    public Booking booking() {
        return journey.booking();
    }

    public String pnr() {
        return journey.pnr();
    }
}
