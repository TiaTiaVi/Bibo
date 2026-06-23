package com.example.bibo.state;

import com.example.bibo.model.OutcomeTier;
import com.example.bibo.model.SunlightLevel;

/**
 * Central, in-memory game state for Bibo's Planting Diary.
 *
 * <p>Implemented as a simple singleton so any fragment can read/write progress
 * without plumbing arguments through navigation. Because every screen is
 * portrait-locked, we don't worry about configuration-change recreation here;
 * the single Activity + this singleton live for the whole app session.
 *
 * <p>This is intentionally a plain mutable holder for now. When we build out
 * each page we can add convenience mutators and (optionally) a ViewModel
 * wrapper, but the fields below are the agreed contract for the whole app.
 */
public final class AppState {

    // ----- Page indices -----
    /** 1..10 for the ten story pages. 0 = not started. */
    public int currentPageIndex = 0;

    // ----- Page 3: Plant Parts (Dynamic Annotation) -----
    /** Which of the 4 parts have been tapped/learned. Index map: see PART_* constants. */
    public final boolean[] plantPartsLearned = new boolean[4];
    public static final int PART_FLOWER = 0;
    public static final int PART_STEM   = 1;
    public static final int PART_LEAF   = 2;
    public static final int PART_ROOT   = 3;

    // ----- Page 2: Farm Arrival -----
    /** True once Bibo has walked to Uncle and the story advanced past Page 2. */
    public boolean farmArrivalComplete = false;

    // ----- Page 4: Drag-and-Drop Quiz -----
    public boolean quizPage4Complete = false;

    // ----- Page 7: Planting Simulation (inputs) -----
    /** Water amount, slider 0..10. */
    public int simWater = 0;
    /** Sunlight setting (SHADE / PARTIAL / FULL). */
    public SunlightLevel simSunlight = SunlightLevel.PARTIAL;
    /** Nutrients amount, slider 0..10. */
    public int simNutrients = 0;
    /** Result of the simulation. Null until calculateSimulationOutcome() runs. */
    public OutcomeTier simulationOutcomeTier = null;

    // ----- Page 8: Growth Dream Sequence -----
    /** 0..4 transformation cycle: Seed, Sprouting, Seedling, Flowering, Fruit (then wraps to Seed). */
    public int growthStageIndex = 0;
    public static final int GROWTH_STAGE_COUNT = 5;
    /** True once the dream has reached the Fruit stage at least once (gates the Next button). */
    public boolean hasCycledOnce = false;

    // ----- Page 10: Final Recap Quiz -----
    /** Number of correct answers, out of 6. */
    public int finalQuizScore = 0;
    /** Per-question correctness, for the review screen. Index 0..5 = question 1..6. */
    public final boolean[] finalQuizAnswers = new boolean[6];
    public static final int FINAL_QUIZ_QUESTION_COUNT = 6;

    // ----- Singleton plumbing -----
    private static AppState instance;

    private AppState() { }

    public static synchronized AppState get() {
        if (instance == null) {
            instance = new AppState();
        }
        return instance;
    }

    // ----- Convenience helpers (kept tiny for the skeleton) -----

    /** True once all four plant parts on Page 3 have been tapped. */
    public boolean allPlantPartsLearned() {
        for (boolean learned : plantPartsLearned) {
            if (!learned) return false;
        }
        return true;
    }

    /**
     * Placeholder scoring for the planting simulation. Real tuning happens when
     * we build Page 7; for now it gives a sensible non-null tier so downstream
     * screens have something to render. Logic: reward water + nutrients in a
     * healthy band and FULL/PARTIAL sun; punish extremes and SHADE.
     */
    public OutcomeTier calculateSimulationOutcome() {
        int score = 0;
        // Water: best around 5-7.
        if (simWater >= 4 && simWater <= 8) score += 2;
        else if (simWater >= 2) score += 1;
        // Nutrients: best around 4-8.
        if (simNutrients >= 4 && simNutrients <= 8) score += 2;
        else if (simNutrients >= 2) score += 1;
        // Sunlight.
        if (simSunlight == SunlightLevel.FULL) score += 2;
        else if (simSunlight == SunlightLevel.PARTIAL) score += 1;

        if (score >= 5)      simulationOutcomeTier = OutcomeTier.EXCELLENT;
        else if (score >= 3) simulationOutcomeTier = OutcomeTier.HEALTHY;
        else if (score >= 1) simulationOutcomeTier = OutcomeTier.WEAK;
        else                 simulationOutcomeTier = OutcomeTier.DEAD;
        return simulationOutcomeTier;
    }

    /** Wipe all progress back to a fresh start (useful for a "Play again" button). */
    public void reset() {
        currentPageIndex = 0;
        for (int i = 0; i < plantPartsLearned.length; i++) plantPartsLearned[i] = false;
        farmArrivalComplete = false;
        quizPage4Complete = false;
        simWater = 0;
        simSunlight = SunlightLevel.PARTIAL;
        simNutrients = 0;
        simulationOutcomeTier = null;
        growthStageIndex = 0;
        hasCycledOnce = false;
        finalQuizScore = 0;
        for (int i = 0; i < finalQuizAnswers.length; i++) finalQuizAnswers[i] = false;
    }
}
