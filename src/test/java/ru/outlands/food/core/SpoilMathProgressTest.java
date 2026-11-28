package ru.outlands.food.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class SpoilMathProgressTest {

    private static final long HOUR = 3_600_000L;
    private static final long DAY = 24 * HOUR;
    /** Default preset: 8.3%, 75%, 91.7%, 100%. */
    private static final StageBounds DEFAULT = StageBounds.of(83, 750, 917, 1000);

    // --- age ---

    @Test
    void ageIsRateTimesElapsed() {
        assertEquals(1500, SpoilMath.ageMillis(0, 1.5, 1000));
        assertEquals(1000, SpoilMath.ageMillis(0, 1.0, 1000));
    }

    @Test
    void ageIsFlooredToWholeMilliseconds() {
        assertEquals(3, SpoilMath.ageMillis(0, 0.3, 10));
        assertEquals(3, SpoilMath.ageMillis(0, 0.35, 10));
    }

    @Test
    void anAnchorInTheFutureGivesZeroAge() {
        assertEquals(0, SpoilMath.ageMillis(5000, 1.0, 1000));
    }

    @Test
    void aNonPositiveRateGivesZeroAge() {
        assertEquals(0, SpoilMath.ageMillis(0, 0.0, 1000));
        assertEquals(0, SpoilMath.ageMillis(0, -2.0, 1000));
    }

    @Test
    void aNonFiniteRateIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> SpoilMath.ageMillis(0, Double.NaN, 1000));
        assertThrows(IllegalArgumentException.class, () -> SpoilMath.ageMillis(0, Double.POSITIVE_INFINITY, 1000));
    }

    @Test
    void ageSaturatesInsteadOfOverflowing() {
        assertEquals(Long.MAX_VALUE, SpoilMath.ageMillis(Long.MIN_VALUE, 1.0, Long.MAX_VALUE));
        assertEquals(Long.MAX_VALUE, SpoilMath.ageMillis(0, 1e10, Long.MAX_VALUE));
    }

    // --- progress ---

    @Test
    void progressIsAgeShareOfTheLifetimeInPermille() {
        assertEquals(500, SpoilMath.progressPermille(0, 1.0, 12 * HOUR, DAY));
        assertEquals(0, SpoilMath.progressPermille(0, 1.0, 0, DAY));
        assertEquals(1000, SpoilMath.progressPermille(0, 1.0, DAY, DAY));
    }

    @Test
    void progressIsFlooredAtTheStageBoundary() {
        long boundary = DAY * 83 / 1000; // 8.3% of 24h = 7 171 200 ms exactly
        assertEquals(83, SpoilMath.progressPermille(0, 1.0, boundary, DAY));
        assertEquals(82, SpoilMath.progressPermille(0, 1.0, boundary - 1, DAY));
    }

    @Test
    void rateSpeedsUpAndSlowsDownProgress() {
        assertEquals(500, SpoilMath.progressPermille(0, 2.0, 6 * HOUR, DAY));
        assertEquals(500, SpoilMath.progressPermille(0, 0.5, DAY, DAY));
    }

    @Test
    void progressSurvivesProductsThatOverflowLong() {
        long lifetime = 4_000_000_000_000_000_000L;
        assertEquals(500, SpoilMath.progressPermille(0, 1.0, lifetime / 2, lifetime));
    }

    @Test
    void progressSaturatesAtIntMax() {
        assertEquals(Integer.MAX_VALUE, SpoilMath.progressPermille(0, 1.0, Long.MAX_VALUE / 2, 1000));
    }

    @Test
    void progressRejectsANonPositiveLifetime() {
        assertThrows(IllegalArgumentException.class, () -> SpoilMath.progressPermille(0, 1.0, 1000, 0));
    }

    // --- stage ---

    @Test
    void stageIsTheFirstOneWhoseEndIsAboveTheProgress() {
        assertEquals(0, SpoilMath.stageIndex(DEFAULT, 0));
        assertEquals(0, SpoilMath.stageIndex(DEFAULT, 82));
        assertEquals(1, SpoilMath.stageIndex(DEFAULT, 83));
        assertEquals(1, SpoilMath.stageIndex(DEFAULT, 749));
        assertEquals(2, SpoilMath.stageIndex(DEFAULT, 750));
        assertEquals(2, SpoilMath.stageIndex(DEFAULT, 916));
        assertEquals(3, SpoilMath.stageIndex(DEFAULT, 917));
        assertEquals(3, SpoilMath.stageIndex(DEFAULT, 999));
    }

    @Test
    void thousandPermilleAndMoreIsRotAndHasNoStage() {
        assertEquals(SpoilMath.NO_STAGE, SpoilMath.stageIndex(DEFAULT, 1000));
        assertEquals(SpoilMath.NO_STAGE, SpoilMath.stageIndex(DEFAULT, 5000));
        assertEquals(SpoilMath.NO_STAGE, SpoilMath.stageIndex(DEFAULT, Integer.MAX_VALUE));
        assertEquals(SpoilMath.NO_STAGE, SpoilMath.stageIndex(StageBounds.of(1000), 1000));
    }

    @Test
    void stageRejectsNegativeProgress() {
        assertThrows(IllegalArgumentException.class, () -> SpoilMath.stageIndex(DEFAULT, -1));
    }

    @Test
    void stageAtTheLastBoundaryIsTheLastStageJustBelow() {
        assertEquals(0, SpoilMath.stageIndex(StageBounds.of(1000), 999));
    }
}
