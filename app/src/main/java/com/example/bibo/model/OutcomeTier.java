package com.example.bibo.model;

/**
 * Result tier of the planting simulation (Page 7) and also the visual
 * "Your Plant Result" column. Stays null in AppState until calculated.
 */
public enum OutcomeTier {
    DEAD,
    WEAK,
    HEALTHY,
    EXCELLENT
}
