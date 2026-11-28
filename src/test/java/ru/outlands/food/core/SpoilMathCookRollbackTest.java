package ru.outlands.food.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class SpoilMathCookRollbackTest {

    private static final long MIN = 60_000L;
    private static final long HOUR = 3_600_000L;
    private static final long NOW = 200 * HOUR;
    /** Default preset: 8.3%, 75%, 91.7%, 100%. */
    private static final StageBounds DEFAULT = StageBounds.of(83, 750, 917, 1000);

    /** 24h raw item, batch of 1 ms so that expectations are exact. */
    private static final SpoilCurve RAW = new SpoilCurve(24 * HOUR, DEFAULT, 1);
    /** 48h cooked result with the same four stages. */
    private static final SpoilCurve COOKED = new SpoilCurve(48 * HOUR, DEFAULT, 1);

    private static long cook(long sourceAge, SpoilCurve result) {
        return SpoilMath.cookAnchor(NOW, NOW - sourceAge, 1.0, RAW, result, 1.0);
    }

    @Test
    void freshSourceKeepsItsProgress() {
        // 5% of 24h = 1.2h; 5% of 48h = 2.4h
        assertEquals(NOW - 8_640_000, cook(4_320_000, COOKED));
    }

    @Test
    void anUntouchedSourceGivesAFreshResult() {
        assertEquals(NOW, cook(0, COOKED));
    }

    @Test
    void staleSourceMovesToFreshKeepingTheRelativePosition() {
        // source at 41.65% is halfway through "stale" (8.3%..75%); the result lands halfway through "fresh":
        // 4.15% of 48h = 7 171 200 ms
        long sourceAge = 35_985_600;
        assertEquals(NOW - 7_171_200, cook(sourceAge, COOKED));
    }

    @Test
    void theRelativePositionIsTheSameBeforeAndAfter() {
        long sourceAge = 35_985_600;
        long anchor = cook(sourceAge, COOKED);

        int resultProgress = SpoilMath.progressPermille(anchor, 1.0, NOW, COOKED.lifetimeMs());
        assertEquals(0, SpoilMath.stageIndex(DEFAULT, resultProgress));
        // 41 permille of an 83-permille stage, i.e. the middle
        assertEquals(41, resultProgress);
    }

    @Test
    void theStartOfAStageMapsToTheStartOfThePreviousOne() {
        // "old" starts at 75%: 64 800 000 ms of 24h. Result: start of "stale" = 8.3% of 48h
        assertEquals(NOW - 14_342_400, cook(64_800_000, COOKED));
    }

    @Test
    void spoiledSourceIsCappedByTheResultStageCount() {
        // result has two stages (0..50%, 50%..100%): source stage 3 gives min(3 - 1, 2 - 1) = 1.
        // Source at 95.85% is halfway through "spoiled" (91.7%..100%), the result lands at 75% of 10h.
        SpoilCurve twoStages = new SpoilCurve(10 * HOUR, StageBounds.of(500, 1000), 1);
        assertEquals(NOW - 27_000_000, cook(82_814_400, twoStages));
    }

    @Test
    void aSingleStageResultCoversTheWholeLifetime() {
        // source halfway through "stale" -> min(0, 0) = stage 0 of 0..100%: 50% of 10h
        SpoilCurve oneStage = new SpoilCurve(10 * HOUR, StageBounds.of(1000), 1);
        assertEquals(NOW - 18_000_000, cook(35_985_600, oneStage));
    }

    @Test
    void theResultRateScalesTheElapsedTime() {
        // result age 8 640 000 ms at rate 2.0 is 4 320 000 ms of elapsed time
        long anchor = SpoilMath.cookAnchor(NOW, NOW - 4_320_000, 1.0, RAW, COOKED, 2.0);
        assertEquals(NOW - 4_320_000, anchor);
    }

    @Test
    void theSourceRateScalesTheSourceAge() {
        // 2.4h of elapsed time at rate 2.0 is 4.8h of age = 20% of 24h: "stale", position (200 - 83) / 667
        long anchor = SpoilMath.cookAnchor(NOW, NOW - 2 * HOUR - 24 * MIN, 2.0, RAW, COOKED, 1.0);
        int resultProgress = SpoilMath.progressPermille(anchor, 1.0, NOW, COOKED.lifetimeMs());
        assertEquals(0, SpoilMath.stageIndex(DEFAULT, resultProgress));
        assertEquals(14, resultProgress); // 117 / 667 of 83 permille = 14.56
    }

    @Test
    void theResultAnchorIsRoundedDownToTheResultBatch() {
        SpoilCurve batched = new SpoilCurve(48 * HOUR, DEFAULT, 30 * MIN);
        long anchor = cook(4_320_000, batched);

        // unrounded: NOW - 2.4h = 197h36m; rounded down: 197h30m, i.e. NOW - 2.5h (older, never younger)
        assertEquals(NOW - 150 * MIN, anchor);
        assertEquals(0, anchor % batched.batchMs());
    }

    @Test
    void aRottenSourceHasNoStageToRollBackFrom() {
        assertThrows(IllegalArgumentException.class, () -> cook(24 * HOUR, COOKED));
    }

    @Test
    void anAnchorInTheFutureCountsAsFresh() {
        assertEquals(NOW, SpoilMath.cookAnchor(NOW, NOW + HOUR, 1.0, RAW, COOKED, 1.0));
    }

    @Test
    void aSourceThatDoesNotAgeGivesAFreshResult() {
        assertEquals(NOW, SpoilMath.cookAnchor(NOW, NOW - 10 * HOUR, 0.0, RAW, COOKED, 1.0));
    }

    @Test
    void aNonPositiveResultRateIsRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> SpoilMath.cookAnchor(NOW, NOW - HOUR, 1.0, RAW, COOKED, 0.0));
    }

    @Test
    void theAgeOfTheResultIsRoundedUpToAWholeMillisecondNeverDown() {
        // fresh source: 3 ms of 1 000 000 ms; exact result age = 3 * 7 777 777 / 1 000 000 = 23.33 ms -> 24
        SpoilCurve source = new SpoilCurve(1_000_000, DEFAULT, 1);
        SpoilCurve result = new SpoilCurve(7_777_777, DEFAULT, 1);

        long anchor = SpoilMath.cookAnchor(NOW, NOW - 3, 1.0, source, result, 1.0);

        assertEquals(NOW - 24, anchor);
    }
}
