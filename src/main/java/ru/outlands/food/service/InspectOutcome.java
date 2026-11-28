package ru.outlands.food.service;

/** Result of {@link SpoilService#inspect}. */
public enum InspectOutcome {
    /** Not food of any profile, empty, or marked by a newer plugin version: nothing was touched. */
    IGNORED,
    /** Food, already up to date: nothing was written. */
    UNCHANGED,
    /** The mark or the display was written: the caller should put the stack back into its slot. */
    CHANGED,
    /** The food is 100% spoiled; the rot hook was called. */
    ROTTEN
}
