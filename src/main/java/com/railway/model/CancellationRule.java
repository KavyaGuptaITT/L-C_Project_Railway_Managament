package com.railway.model;

import java.math.BigDecimal;
import java.util.Optional;

/**
 * A refund tier: applies when {@code minHoursBefore < hoursLeft <= maxHoursBefore}.
 * An empty maximum means "no upper bound".
 */
public record CancellationRule(int ruleId, int minHoursBefore, Optional<Integer> maxHoursBefore,
                               BigDecimal chargePercent) {

    public boolean appliesTo(double hoursBeforeDeparture) {
        boolean aboveMinimum = hoursBeforeDeparture > minHoursBefore;
        boolean withinMaximum = maxHoursBefore.map(max -> hoursBeforeDeparture <= max).orElse(true);
        return aboveMinimum && withinMaximum;
    }

    public boolean overlaps(CancellationRule other) {
        int thisMax = maxHoursBefore.orElse(Integer.MAX_VALUE);
        int otherMax = other.maxHoursBefore.orElse(Integer.MAX_VALUE);
        return minHoursBefore < otherMax && other.minHoursBefore < thisMax;
    }

    public String describe() {
        String upper = maxHoursBefore.map(max -> max + " h").orElse("any time");
        return "more than " + minHoursBefore + " h up to " + upper + " before departure: "
                + chargePercent.stripTrailingZeros().toPlainString() + "% charge";
    }
}
