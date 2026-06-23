package com.example.bibo.model;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/**
 * Pure unit tests for the Page 7 growth scoring. No Android needed — runs as a
 * plain JUnit test (./gradlew test).
 */
public class GrowthScorerTest {

    @Test
    public void perfectChoices_excellent() {
        // water in 5-7, nutrients in 4-6, full sun -> deviation 0
        assertEquals(OutcomeTier.EXCELLENT, GrowthScorer.scoreGrowth(6, 5, SunlightLevel.FULL));
        assertEquals(OutcomeTier.EXCELLENT, GrowthScorer.scoreGrowth(5, 6, SunlightLevel.FULL));
    }

    @Test
    public void perfectButWrongSun_healthy() {
        // only the sunlight penalty (3) -> HEALTHY
        assertEquals(OutcomeTier.HEALTHY, GrowthScorer.scoreGrowth(6, 5, SunlightLevel.PARTIAL));
        assertEquals(OutcomeTier.HEALTHY, GrowthScorer.scoreGrowth(6, 5, SunlightLevel.SHADE));
    }

    @Test
    public void slightlyOff_healthy() {
        // water 4 (dist 1) + nutrients 3 (dist 1) + full sun (0) = 2 -> HEALTHY
        assertEquals(OutcomeTier.HEALTHY, GrowthScorer.scoreGrowth(4, 3, SunlightLevel.FULL));
    }

    @Test
    public void moderatelyOff_weak() {
        // water 9 (dist 2) + nutrients 8 (dist 2) + full sun (0) = 4 -> WEAK
        assertEquals(OutcomeTier.WEAK, GrowthScorer.scoreGrowth(9, 8, SunlightLevel.FULL));
    }

    @Test
    public void terribleChoices_dead() {
        // water 0 (dist 5) + nutrients 0 (dist 4) + shade (3) = 12 -> DEAD
        assertEquals(OutcomeTier.DEAD, GrowthScorer.scoreGrowth(0, 0, SunlightLevel.SHADE));
        assertEquals(OutcomeTier.DEAD, GrowthScorer.scoreGrowth(10, 10, SunlightLevel.SHADE));
    }

    @Test
    public void waterOnly_teachesTooLittleJustRightTooMuch() {
        assertEquals(OutcomeTier.DEAD, GrowthScorer.scoreByWater(0));        // no water
        assertEquals(OutcomeTier.WEAK, GrowthScorer.scoreByWater(2));        // too little
        assertEquals(OutcomeTier.HEALTHY, GrowthScorer.scoreByWater(4));     // close
        assertEquals(OutcomeTier.EXCELLENT, GrowthScorer.scoreByWater(6));   // just right
        assertEquals(OutcomeTier.HEALTHY, GrowthScorer.scoreByWater(8));     // close
        assertEquals(OutcomeTier.WEAK, GrowthScorer.scoreByWater(10));       // too much
    }

    @Test
    public void distanceFromRange_basics() {
        assertEquals(0, GrowthScorer.distanceFromRange(6, 5, 7));
        assertEquals(2, GrowthScorer.distanceFromRange(3, 5, 7));
        assertEquals(3, GrowthScorer.distanceFromRange(10, 5, 7));
    }
}
