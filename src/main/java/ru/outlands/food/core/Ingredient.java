package ru.outlands.food.core;

/**
 * One crafting ingredient as seen by {@link SpoilMath#averageProgressPermille}.
 *
 * @param edible           whether the ingredient has a spoilage profile; inedible ones are ignored by the average
 * @param progressPermille progress of an edible ingredient, 0 when it has no mark yet
 */
public record Ingredient(boolean edible, int progressPermille) {

    /** Validates the progress. */
    public Ingredient {
        if (progressPermille < 0) {
            throw new IllegalArgumentException("progress must not be negative, got " + progressPermille);
        }
    }

    /** An ingredient without a profile (bowl, wheat, sugar): not counted. */
    public static Ingredient inedible() {
        return new Ingredient(false, 0);
    }

    /** An edible ingredient with the given progress. */
    public static Ingredient edible(int progressPermille) {
        return new Ingredient(true, progressPermille);
    }

    /** An edible ingredient that has no mark yet: counted as fresh (0%). */
    public static Ingredient unmarked() {
        return edible(0);
    }
}
