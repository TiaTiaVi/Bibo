package com.example.bibo.model;

/**
 * Pure, UI-independent scoring for the Page 7 planting simulation.
 *
 * <p>Kept in its own plain-Java class (no Android, no AppState) so the growth
 * logic can be unit-tested directly — see {@code GrowthScorerTest}. Tune the
 * named constants below to rebalance difficulty.
 */
public final class GrowthScorer {

    // ----- Ideal ranges (tune freely) -----
    public static final int IDEAL_WATER_MIN = 5, IDEAL_WATER_MAX = 7;
    public static final int IDEAL_NUTRIENTS_MIN = 4, IDEAL_NUTRIENTS_MAX = 6;
    public static final SunlightLevel IDEAL_SUNLIGHT = SunlightLevel.FULL;   // tomatoes love full sun
    public static final int SUNLIGHT_PENALTY = 3;

    // ----- Outcome thresholds on total deviation (lower = better) -----
    public static final int THRESHOLD_EXCELLENT = 1;   // totalDeviation <= 1 -> EXCELLENT
    public static final int THRESHOLD_HEALTHY = 3;     // <= 3 -> HEALTHY
    public static final int THRESHOLD_WEAK = 6;        // <= 6 -> WEAK, else DEAD

    // Water-only mode (Page 7): a single sweet spot in the middle.
    public static final int IDEAL_WATER_CENTER = 6;   // 0..10 scale

    private GrowthScorer() { }

    /**
     * Score a plant grown with a given water amount and full sun (Page 7 flow,
     * no plant food). Teaches "too little / just right / too much":
     * none = dead, middle = excellent, extremes = weak.
     */
    public static OutcomeTier scoreByWater(int water) {
        if (water <= 0) return OutcomeTier.DEAD;          // no water at all
        int d = Math.abs(water - IDEAL_WATER_CENTER);
        if (d == 0) return OutcomeTier.EXCELLENT;          // just right
        if (d <= 2) return OutcomeTier.HEALTHY;            // close
        if (d <= 4) return OutcomeTier.WEAK;               // too little / too much
        return OutcomeTier.DEAD;
    }

    /**
     * Score the player's choices into an outcome tier.
     *
     * @param water     0..10
     * @param nutrients 0..10
     * @param sun       chosen sunlight level
     */
    public static OutcomeTier scoreGrowth(int water, int nutrients, SunlightLevel sun) {
        int totalDeviation =
                distanceFromRange(water, IDEAL_WATER_MIN, IDEAL_WATER_MAX)
                        + distanceFromRange(nutrients, IDEAL_NUTRIENTS_MIN, IDEAL_NUTRIENTS_MAX)
                        + (sun == IDEAL_SUNLIGHT ? 0 : SUNLIGHT_PENALTY);

        if (totalDeviation <= THRESHOLD_EXCELLENT) return OutcomeTier.EXCELLENT;
        if (totalDeviation <= THRESHOLD_HEALTHY) return OutcomeTier.HEALTHY;
        if (totalDeviation <= THRESHOLD_WEAK) return OutcomeTier.WEAK;
        return OutcomeTier.DEAD;
    }

    /** 0 if v is inside [min,max], otherwise the distance to the nearest edge. */
    public static int distanceFromRange(int v, int min, int max) {
        if (v < min) return min - v;
        if (v > max) return v - max;
        return 0;
    }
}
