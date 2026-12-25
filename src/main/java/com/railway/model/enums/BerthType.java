package com.railway.model.enums;

/** Matches the CHECK constraint on Seats.BerthType. */
public enum BerthType {
    LOWER, MIDDLE, UPPER, SIDE_LOWER, SIDE_UPPER, SEAT;

    private static final BerthType[] SLEEPER_BAY = {LOWER, MIDDLE, UPPER, LOWER, MIDDLE, UPPER, SIDE_LOWER, SIDE_UPPER};
    private static final BerthType[] AC_THREE_TIER_BAY = {LOWER, MIDDLE, UPPER};
    private static final BerthType[] TWO_TIER_BAY = {LOWER, UPPER};

    /** Berth layout used when an administrator generates seats for a coach. */
    public static BerthType forSeat(String classCode, int seatNumber) {
        BerthType[] bay = switch (classCode) {
            case "SL" -> SLEEPER_BAY;
            case "3A" -> AC_THREE_TIER_BAY;
            case "2A", "1A" -> TWO_TIER_BAY;
            default -> new BerthType[] {SEAT};
        };
        return bay[(seatNumber - 1) % bay.length];
    }
}
