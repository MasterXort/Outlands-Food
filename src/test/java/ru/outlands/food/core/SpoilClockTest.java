package ru.outlands.food.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class SpoilClockTest {

    private static final long REAL = 1_800_000_000_123L;

    @Test
    void scaleOfOneIsTheIdentity() {
        assertEquals(REAL, SpoilClock.scale(REAL, 1.0));
    }

    @Test
    void scaleMultipliesTheTimestamp() {
        assertEquals(REAL * 60, SpoilClock.scale(REAL, 60.0));
        assertEquals(1000, SpoilClock.scale(2000, 0.5));
    }

    @Test
    void scaleRejectsNonPositiveOrNonFiniteValues() {
        assertThrows(IllegalArgumentException.class, () -> SpoilClock.scale(REAL, 0.0));
        assertThrows(IllegalArgumentException.class, () -> SpoilClock.scale(REAL, -1.0));
        assertThrows(IllegalArgumentException.class, () -> SpoilClock.scale(REAL, Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> SpoilClock.scale(REAL, Double.POSITIVE_INFINITY));
    }

    @Test
    void nowAppliesTheScaleToTheRealClockInOnePlace() {
        SpoilClock clock = new SpoilClock(10.0, () -> 5_000L);

        assertEquals(50_000L, clock.now());
    }

    @Test
    void constructorRejectsAnInvalidScale() {
        assertThrows(IllegalArgumentException.class, () -> new SpoilClock(0.0, () -> 1L));
    }

    @Test
    void systemClockOfScaleOneFollowsTheRealTime() {
        long before = System.currentTimeMillis();
        long now = SpoilClock.system(1.0).now();
        long after = System.currentTimeMillis();

        assertEquals(true, now >= before && now <= after);
    }
}
