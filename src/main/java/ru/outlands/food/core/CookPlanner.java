package ru.outlands.food.core;

import java.util.Optional;

/**
 * Mark of a cooked result (spec 9.1), without Bukkit.
 */
public final class CookPlanner {

    private CookPlanner() {
    }

    /**
     * Rolls the source back by one stage ({@link SpoilMath#cookAnchor}) and builds the mark of the result.
     *
     * @param source        current mark of the source (an unmarked source is marked fresh by the caller first)
     * @param sourceCurve   curve of the source's profile
     * @param resultProfile id of the result's profile
     * @param resultCurve   curve of the result's profile
     * @param nowMs         spoilage time from the {@code SpoilClock}
     * @param resultRate    rate of the place where the result appears, finite and positive
     * @return the mark of the result without a shown stage, or empty if the source is already rotten (it turns into
     *         rot instead of being cooked, spec 5 step 5)
     * @throws IllegalArgumentException if the result rate is not finite and positive
     */
    public static Optional<SpoilData> plan(SpoilData source, SpoilCurve sourceCurve, String resultProfile,
                                           SpoilCurve resultCurve, long nowMs, double resultRate) {
        int progress = SpoilMath.progressPermille(source.anchor(), source.rate(), nowMs, sourceCurve.lifetimeMs());
        if (SpoilMath.stageIndex(sourceCurve.stages(), progress) == SpoilMath.NO_STAGE) {
            return Optional.empty();
        }
        long anchor = SpoilMath.cookAnchor(nowMs, source.anchor(), source.rate(), sourceCurve, resultCurve, resultRate);
        return Optional.of(new SpoilData(resultProfile, anchor, resultRate, null));
    }
}
