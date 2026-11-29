package ru.outlands.food.core;

import static org.junit.jupiter.api.Assertions.assertSame;

import org.junit.jupiter.api.Test;

class MergeToOlderTest {

    private static final long HOUR = 3_600_000L;
    private static final long NOW = 100 * HOUR;

    private static SpoilData data(long anchor, double rate) {
        return new SpoilData("bread", anchor, rate, null);
    }

    @Test
    void theSmallerAnchorIsOlder() {
        SpoilData old = data(NOW - 10 * HOUR, 1.0);
        SpoilData young = data(NOW - 2 * HOUR, 1.0);

        assertSame(old, MergeToOlder.choose(young, old, NOW));
        assertSame(old, MergeToOlder.choose(old, young, NOW));
    }

    @Test
    void aTieKeepsTheFirstArgument() {
        SpoilData first = data(NOW - 5 * HOUR, 1.0);
        SpoilData second = data(NOW - 5 * HOUR, 1.0);

        assertSame(first, MergeToOlder.choose(first, second, NOW));
    }

    @Test
    void theAgeCountsTheRateNotOnlyTheAnchor() {
        // anchor 4h ago at rate 3 is 12h old, older than anchor 8h ago at rate 1
        SpoilData fast = data(NOW - 4 * HOUR, 3.0);
        SpoilData slow = data(NOW - 8 * HOUR, 1.0);

        assertSame(fast, MergeToOlder.choose(slow, fast, NOW));
    }

    @Test
    void anAnchorInTheFutureIsFresh() {
        SpoilData future = data(NOW + HOUR, 1.0);
        SpoilData past = data(NOW - HOUR, 1.0);

        assertSame(past, MergeToOlder.choose(future, past, NOW));
    }
}
