package ru.outlands.food.core;

import java.util.List;

/**
 * Mark of a crafted result (spec 9.2), without Bukkit.
 */
public final class CraftPlanner {

    private CraftPlanner() {
    }

    /**
     * Averages the ingredients ({@link SpoilMath#averageProgressPermille}) and builds the mark that has that progress
     * now.
     *
     * @param ingredients   one entry per non-empty crafting slot; inedible ones are ignored, unmarked ones are fresh
     * @param resultProfile id of the result's profile
     * @param resultCurve   curve of the result's profile
     * @param nowMs         spoilage time from the {@code SpoilClock}
     * @param resultRate    rate of the place, finite and positive
     * @return the mark of the result without a shown stage
     * @throws IllegalArgumentException if the rate is not finite and positive
     */
    public static SpoilData plan(List<Ingredient> ingredients, String resultProfile, SpoilCurve resultCurve,
                                 long nowMs, double resultRate) {
        int progress = SpoilMath.averageProgressPermille(ingredients);
        long anchor = SpoilMath.anchorForProgress(nowMs, resultRate, progress, resultCurve);
        return new SpoilData(resultProfile, anchor, resultRate, null);
    }
}
