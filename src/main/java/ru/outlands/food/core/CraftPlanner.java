package ru.outlands.food.core;

import java.util.List;
import java.util.Optional;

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

    /**
     * Average of the ingredients (spec 9.2) followed by the one-stage cooking rollback (spec 9.1), for a station
     * that heats several ingredients at once (spec 9.3).
     *
     * <p>The ingredients may have different profiles, so there is no single source curve: the average is read as a
     * share of the lifetime of the <em>result</em>, and its stage and position inside the stage are taken from the
     * result's own stage thresholds. The result is rolled back like a cooked item whose source had that progress,
     * with no batch rounding of the source (only the result's anchor is rounded down to its batch).
     *
     * @param ingredients   one entry per non-empty slot; inedible ones are ignored, unmarked ones are fresh
     * @param resultProfile id of the result's profile
     * @param resultCurve   curve of the result's profile
     * @param nowMs         spoilage time from the {@code SpoilClock}
     * @param resultRate    rate of the place, finite and positive
     * @return the mark of the result without a shown stage, or empty if the average is already 100% or more
     *         (rot, not food)
     * @throws IllegalArgumentException if the rate is not finite and positive
     */
    public static Optional<SpoilData> planWithRollback(List<Ingredient> ingredients, String resultProfile,
                                                       SpoilCurve resultCurve, long nowMs, double resultRate) {
        int progress = SpoilMath.averageProgressPermille(ingredients);
        SpoilCurve exact = new SpoilCurve(resultCurve.lifetimeMs(), resultCurve.stages(), 1);
        long sourceAnchor = SpoilMath.anchorForProgress(nowMs, resultRate, progress, exact);
        if (SpoilMath.stageIndex(resultCurve.stages(), progress) == SpoilMath.NO_STAGE) {
            return Optional.empty();
        }
        long anchor = SpoilMath.cookAnchor(nowMs, sourceAnchor, resultRate, exact, resultCurve, resultRate);
        return Optional.of(new SpoilData(resultProfile, anchor, resultRate, null));
    }
}
