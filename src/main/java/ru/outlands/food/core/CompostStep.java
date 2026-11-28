package ru.outlands.food.core;

/**
 * One manual composting step (spec 8): what a composter does with one rot item.
 *
 * <p>Mirrors the vanilla composter: levels 0..6 accept an item (the item is used up whether or not the level rises),
 * levels 7 and 8 accept nothing.
 *
 * @param consumed whether the item was taken from the player
 * @param newLevel composter level after the step
 * @param raised   whether the level went up
 */
public record CompostStep(boolean consumed, int newLevel, boolean raised) {

    /** Highest level that still accepts an item. */
    public static final int LAST_ACCEPTING_LEVEL = 6;
    private static final int MAX_LEVEL = 8;

    /**
     * Applies one item to a composter.
     *
     * @param level  current composter level, 0..8
     * @param chance chance 0.0..1.0 to raise the level
     * @param roll   random number in {@code [0.0, 1.0)}; the level rises when {@code roll < chance}
     * @return the outcome
     * @throws IllegalArgumentException if an argument is out of range
     */
    public static CompostStep apply(int level, double chance, double roll) {
        if (level < 0 || level > MAX_LEVEL) {
            throw new IllegalArgumentException("composter level out of range 0..8: " + level);
        }
        if (!(chance >= 0.0 && chance <= 1.0)) {
            throw new IllegalArgumentException("compost chance out of range 0.0..1.0: " + chance);
        }
        if (!(roll >= 0.0 && roll < 1.0)) {
            throw new IllegalArgumentException("roll out of range [0.0, 1.0): " + roll);
        }
        if (level > LAST_ACCEPTING_LEVEL) {
            return new CompostStep(false, level, false);
        }
        boolean raised = roll < chance;
        return new CompostStep(true, raised ? level + 1 : level, raised);
    }
}
