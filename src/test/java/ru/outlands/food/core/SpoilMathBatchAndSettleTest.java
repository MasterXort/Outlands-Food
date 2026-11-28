package ru.outlands.food.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SpoilMathBatchAndSettleTest {

    private static final long MIN = 60_000L;
    private static final long HOUR = 3_600_000L;
    private static final long BATCH = 30 * MIN;
    private static final StageBounds DEFAULT = StageBounds.of(83, 750, 917, 1000);
    private static final SpoilCurve BREAD = new SpoilCurve(24 * HOUR, DEFAULT, BATCH);

    // --- batch rounding ---

    @Test
    void roundsDownToTheBatchGrid() {
        assertEquals(30 * MIN, SpoilMath.roundDownToBatch(35 * MIN, BATCH));
        assertEquals(30 * MIN, SpoilMath.roundDownToBatch(59 * MIN + 59_999, BATCH));
        assertEquals(60 * MIN, SpoilMath.roundDownToBatch(60 * MIN, BATCH));
        assertEquals(0, SpoilMath.roundDownToBatch(29 * MIN, BATCH));
    }

    @Test
    void exactMultiplesAreUnchanged() {
        assertEquals(0, SpoilMath.roundDownToBatch(0, BATCH));
        assertEquals(-30 * MIN, SpoilMath.roundDownToBatch(-30 * MIN, BATCH));
    }

    @Test
    void negativeTimestampsStillRoundDown() {
        assertEquals(-30 * MIN, SpoilMath.roundDownToBatch(-1, BATCH));
        assertEquals(-60 * MIN, SpoilMath.roundDownToBatch(-31 * MIN, BATCH));
    }

    @Test
    void roundingNeverMakesAnAnchorYounger() {
        for (long anchor = -100 * MIN; anchor <= 100 * MIN; anchor += 7_777) {
            long rounded = SpoilMath.roundDownToBatch(anchor, BATCH);
            assertTrue(rounded <= anchor);
            assertTrue(anchor - rounded < BATCH);
        }
    }

    @Test
    void roundingRejectsANonPositiveBatch() {
        assertThrows(IllegalArgumentException.class, () -> SpoilMath.roundDownToBatch(5, 0));
    }

    // --- anchor for a wanted progress ---

    @Test
    void anchorForProgressSubtractsTheMatchingAge() {
        long now = 100 * HOUR;
        assertEquals(now - 12 * HOUR, SpoilMath.anchorForProgress(now, 1.0, 500, BREAD));
    }

    @Test
    void anchorForProgressIsRoundedDownSoTheItemIsOlderNotYounger() {
        long now = 100 * HOUR + 10 * MIN;
        long anchor = SpoilMath.anchorForProgress(now, 1.0, 500, BREAD);

        assertEquals(88 * HOUR, anchor);
        // 12h10m of 24h: older than the wanted 50%, by less than one batch (30m is 20.8 permille)
        int progress = SpoilMath.progressPermille(anchor, 1.0, now, BREAD.lifetimeMs());
        assertEquals(506, progress);
    }

    @Test
    void anchorForProgressAccountsForTheRate() {
        long now = 100 * HOUR;
        assertEquals(now - 6 * HOUR, SpoilMath.anchorForProgress(now, 2.0, 500, BREAD));
    }

    @Test
    void zeroProgressGivesTheRoundedNow() {
        assertEquals(100 * HOUR, SpoilMath.anchorForProgress(100 * HOUR + 10 * MIN, 1.0, 0, BREAD));
    }

    @Test
    void anchorForProgressRejectsBadInput() {
        assertThrows(IllegalArgumentException.class, () -> SpoilMath.anchorForProgress(0, 1.0, -1, BREAD));
        assertThrows(IllegalArgumentException.class, () -> SpoilMath.anchorForProgress(0, 0.0, 500, BREAD));
    }

    // --- settle ---

    @Test
    void settleKeepsTheAgeWhenTheRateDoubles() {
        long now = 10 * HOUR;
        long anchor = SpoilMath.settle(0, 1.0, 2.0, now, 1);

        assertEquals(5 * HOUR, anchor);
        assertEquals(SpoilMath.ageMillis(0, 1.0, now), SpoilMath.ageMillis(anchor, 2.0, now));
    }

    @Test
    void settleKeepsTheAgeWhenTheRateHalves() {
        long now = 10 * HOUR;
        long anchor = SpoilMath.settle(0, 1.0, 0.5, now, 1);

        assertEquals(-10 * HOUR, anchor);
        assertEquals(SpoilMath.ageMillis(0, 1.0, now), SpoilMath.ageMillis(anchor, 0.5, now));
    }

    @Test
    void settleRoundsTheElapsedTimeUpSoTheAgeNeverShrinks() {
        long anchor = SpoilMath.settle(990, 1.0, 3.0, 1000, 1);

        assertEquals(996, anchor); // elapsed = ceil(10 / 3) = 4
        assertTrue(SpoilMath.ageMillis(anchor, 3.0, 1000) >= 10);
    }

    @Test
    void settleRoundsDownToTheBatchAndTheAgeOnlyGrows() {
        long now = 100 * HOUR;
        long oldAnchor = 90 * HOUR + 7 * MIN;
        long oldAge = SpoilMath.ageMillis(oldAnchor, 1.0, now);

        long anchor = SpoilMath.settle(oldAnchor, 1.0, 2.0, now, BATCH);
        long newAge = SpoilMath.ageMillis(anchor, 2.0, now);

        assertEquals(95 * HOUR, anchor);
        assertEquals(0, anchor % BATCH);
        assertTrue(newAge >= oldAge);
        assertTrue(newAge - oldAge < 2 * BATCH);
    }

    @Test
    void settleWithTheSameRateOnAGridAnchorChangesNothing() {
        assertEquals(90 * HOUR, SpoilMath.settle(90 * HOUR, 1.0, 1.0, 100 * HOUR, BATCH));
    }

    @Test
    void settleOfAnItemThatDoesNotAgeStartsFromTheRoundedNow() {
        assertEquals(100 * HOUR, SpoilMath.settle(0, 0.0, 1.0, 100 * HOUR + 5 * MIN, BATCH));
    }

    @Test
    void settleOfAnAnchorInTheFutureStartsFromTheRoundedNow() {
        assertEquals(100 * HOUR, SpoilMath.settle(200 * HOUR, 1.0, 2.0, 100 * HOUR + 5 * MIN, BATCH));
    }

    @Test
    void settleRejectsANonPositiveNewRate() {
        assertThrows(IllegalArgumentException.class, () -> SpoilMath.settle(0, 1.0, 0.0, 1000, 1));
        assertThrows(IllegalArgumentException.class, () -> SpoilMath.settle(0, 1.0, -1.0, 1000, 1));
    }
}
