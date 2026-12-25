package com.railway.model;

/** A waiting-list traveller who has just been given a confirmed seat. */
public record PromotionNotice(String pnr, String travellerName, int previousWaitlistNumber, String seatLabel) {

    public String message() {
        return "PNR " + pnr + ": " + travellerName + " moved from WL " + previousWaitlistNumber
                + " to CONFIRMED (" + seatLabel + ")";
    }
}
