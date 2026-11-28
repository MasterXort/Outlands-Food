package ru.outlands.food.core;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;
import java.util.List;

/**
 * Pure spoilage formulas (spec sections 3 and 9), no Bukkit.
 *
 * <p>Time values are epoch milliseconds. Progress is an integer permille (8.3% is 83) and is compared as an integer.
 * Every rounding goes in the direction "older": ages are rounded up, anchors down, so no formula can rejuvenate food.
 * Intermediate products that can overflow {@code long} are computed with {@link BigInteger}.
 *
 * <p>Rate contract: a rate that is not above 0 (frozen food is a later stage of the spec) gives age 0 here, so such
 * food does not age. Formulas that divide by a rate (settle, rollback target) require it to be positive. NaN and
 * infinite rates are rejected everywhere.
 */
public final class SpoilMath {

    /** Returned by {@link #stageIndex} when progress is 100% or more: the food is rotten and has no stage. */
    public static final int NO_STAGE = -1;

    private SpoilMath() {
    }

    /**
     * Age in ms: {@code rate * (now - anchor)}, floored. An anchor in the future (clock moved back, time scale
     * changed) and a rate that is not above 0 give age 0. Saturates at {@link Long#MAX_VALUE}.
     *
     * @throws IllegalArgumentException if the rate is NaN or infinite
     */
    public static long ageMillis(long anchorMs, double rate, long nowMs) {
        Exact.requireFinite(rate);
        long elapsed = Exact.saturatingSub(nowMs, anchorMs);
        if (rate <= 0 || elapsed <= 0) {
            return 0;
        }
        if (rate == 1.0) {
            return elapsed;
        }
        BigInteger age = BigDecimal.valueOf(rate).multiply(BigDecimal.valueOf(elapsed))
                .setScale(0, RoundingMode.FLOOR).toBigInteger();
        return Exact.toLongSaturated(age);
    }

    /**
     * Progress in permille: {@code floor(age * 1000 / lifetime)}, saturating at {@link Integer#MAX_VALUE}.
     *
     * @throws IllegalArgumentException if the lifetime is not positive or the rate is NaN or infinite
     */
    public static int progressPermille(long anchorMs, double rate, long nowMs, long lifetimeMs) {
        if (lifetimeMs <= 0) {
            throw new IllegalArgumentException("lifetime must be positive, got " + lifetimeMs);
        }
        return Exact.permille(ageMillis(anchorMs, rate, nowMs), lifetimeMs);
    }

    /**
     * Index of the first stage whose end is above the progress, or {@link #NO_STAGE} at 1000 and above (rot).
     *
     * @throws IllegalArgumentException if the progress is negative
     */
    public static int stageIndex(StageBounds stages, int progressPermille) {
        if (progressPermille < 0) {
            throw new IllegalArgumentException("progress must not be negative, got " + progressPermille);
        }
        if (progressPermille >= 1000) {
            return NO_STAGE;
        }
        for (int i = 0; i < stages.count(); i++) {
            if (progressPermille < stages.end(i)) {
                return i;
            }
        }
        return NO_STAGE;
    }

    /**
     * Rounds a timestamp down to the batch grid counted from the epoch ({@code ms - ms mod batch}, also for negative
     * values). Rounding down means older, so it never rejuvenates.
     *
     * @throws IllegalArgumentException if the batch is not positive
     */
    public static long roundDownToBatch(long ms, long batchMs) {
        if (batchMs <= 0) {
            throw new IllegalArgumentException("batch must be positive, got " + batchMs);
        }
        return Exact.saturatingSub(ms, Math.floorMod(ms, batchMs));
    }

    /**
     * Anchor that gives (at least) the wanted progress at {@code now}: used for a manual {@code set} and for a
     * crafting average. Rounded down to the curve's batch.
     *
     * @throws IllegalArgumentException if the progress is negative or the rate is not finite and positive
     */
    public static long anchorForProgress(long nowMs, double rate, int progressPermille, SpoilCurve curve) {
        if (progressPermille < 0) {
            throw new IllegalArgumentException("progress must not be negative, got " + progressPermille);
        }
        return anchorForFraction(nowMs, rate, BigInteger.valueOf(progressPermille), BigInteger.valueOf(1000), curve);
    }

    /**
     * New anchor after a rate change that keeps the age: {@code anchor' = now - age / newRate}. The elapsed time is
     * rounded up and the anchor down to the batch, so the age may only grow. Food that does not age (rate not above
     * 0, or an anchor in the future) restarts from the rounded {@code now}.
     *
     * @throws IllegalArgumentException if the new rate is not finite and positive, the old rate is NaN or infinite,
     *                                  or the batch is not positive
     */
    public static long settle(long anchorMs, double oldRate, double newRate, long nowMs, long batchMs) {
        Exact.requireFinite(oldRate);
        Exact.requirePositive(newRate);
        long elapsed = Exact.saturatingSub(nowMs, anchorMs);
        if (oldRate <= 0 || elapsed <= 0) {
            return roundDownToBatch(nowMs, batchMs);
        }
        BigInteger newElapsed = BigDecimal.valueOf(elapsed).multiply(BigDecimal.valueOf(oldRate))
                .divide(BigDecimal.valueOf(newRate), 0, RoundingMode.CEILING).toBigInteger();
        return roundDownToBatch(Exact.saturatingSub(nowMs, Exact.toLongSaturated(newElapsed)), batchMs);
    }

    /**
     * Anchor of a cooked result: the source rolled back by one stage, keeping its relative position inside the stage
     * (spec 9.1).
     *
     * <p>The source stage index {@code i} maps to the result stage {@code min(i - 1, resultStageCount - 1)}. A source in
     * its first stage is not rolled back: the result keeps the source's progress. All fractions are exact; only the
     * final age of the result is rounded up to a whole millisecond and the anchor down to the result's batch.
     *
     * @param resultRate rate of the place where the result appears, must be finite and positive
     * @throws IllegalArgumentException if the source is already rotten or the result rate is not valid
     */
    public static long cookAnchor(long nowMs, long sourceAnchorMs, double sourceRate, SpoilCurve source,
                                  SpoilCurve result, double resultRate) {
        Exact.requirePositive(resultRate);
        long ageMs = ageMillis(sourceAnchorMs, sourceRate, nowMs);
        int index = stageIndex(source.stages(), Exact.permille(ageMs, source.lifetimeMs()));
        BigInteger age = BigInteger.valueOf(ageMs);
        BigInteger lifetime = BigInteger.valueOf(source.lifetimeMs());
        if (index == NO_STAGE) {
            throw new IllegalArgumentException("the source is rotten, there is no stage to roll back from");
        }
        if (index == 0) {
            return anchorForFraction(nowMs, resultRate, age, lifetime, result);
        }
        int target = Math.min(index - 1, result.stages().count() - 1);
        BigInteger stageLength = BigInteger.valueOf(source.stages().end(index) - source.stages().start(index));
        BigInteger denominator = stageLength.multiply(lifetime);
        // position inside the stage = numerator / denominator, in 0..1
        BigInteger numerator = age.multiply(BigInteger.valueOf(1000))
                .subtract(BigInteger.valueOf(source.stages().start(index)).multiply(lifetime));
        BigInteger targetStart = BigInteger.valueOf(result.stages().start(target));
        BigInteger targetLength = BigInteger.valueOf(result.stages().end(target) - result.stages().start(target));
        // progress of the result as a fraction of its lifetime:
        // (targetStart + position * targetLength) / 1000
        BigInteger progressNumerator = targetStart.multiply(denominator).add(numerator.multiply(targetLength));
        BigInteger progressDenominator = denominator.multiply(BigInteger.valueOf(1000));
        return anchorForFraction(nowMs, resultRate, progressNumerator, progressDenominator, result);
    }

    /**
     * Average progress of the edible ingredients, floored; an ingredient without a mark is 0. Inedible ingredients
     * are not counted; with no edible ingredient the result is fresh (0).
     */
    public static int averageProgressPermille(List<Ingredient> ingredients) {
        long sum = 0;
        long count = 0;
        for (Ingredient ingredient : ingredients) {
            if (ingredient.edible()) {
                sum += ingredient.progressPermille();
                count++;
            }
        }
        return count == 0 ? 0 : (int) (sum / count);
    }

    /**
     * Anchor for the progress {@code numerator / denominator} (a fraction of the lifetime):
     * {@code now - ceil(lifetime * progress / rate)}, rounded down to the batch.
     */
    private static long anchorForFraction(long nowMs, double rate, BigInteger numerator, BigInteger denominator,
                                          SpoilCurve curve) {
        Exact.requirePositive(rate);
        BigDecimal elapsedTop = new BigDecimal(BigInteger.valueOf(curve.lifetimeMs()).multiply(numerator));
        BigDecimal elapsedBottom = new BigDecimal(denominator).multiply(BigDecimal.valueOf(rate));
        BigInteger elapsed = elapsedTop.divide(elapsedBottom, 0, RoundingMode.CEILING).toBigInteger();
        return roundDownToBatch(Exact.saturatingSub(nowMs, Exact.toLongSaturated(elapsed)), curve.batchMs());
    }
}
