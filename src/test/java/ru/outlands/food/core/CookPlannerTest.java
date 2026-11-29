package ru.outlands.food.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import org.junit.jupiter.api.Test;

class CookPlannerTest {

    private static final long HOUR = 3_600_000L;
    private static final long NOW = 200 * HOUR;
    private static final StageBounds DEFAULT = StageBounds.of(83, 750, 917, 1000);
    private static final SpoilCurve RAW = new SpoilCurve(24 * HOUR, DEFAULT, 1);
    private static final SpoilCurve COOKED = new SpoilCurve(48 * HOUR, DEFAULT, 1);

    private static Optional<SpoilData> cook(long sourceAge) {
        SpoilData source = new SpoilData("raw", NOW - sourceAge, 1.0, "stale");
        return CookPlanner.plan(source, RAW, "cooked", COOKED, NOW, 1.0);
    }

    @Test
    void theResultCarriesTheResultProfileAndRate() {
        SpoilData result = cook(35_985_600).orElseThrow();

        assertEquals("cooked", result.profile());
        assertEquals(1.0, result.rate());
    }

    @Test
    void theAnchorIsTheRollbackOfTheSource() {
        // halfway through "stale" lands halfway through "fresh" of the result: 4.15% of 48h
        assertEquals(NOW - 7_171_200, cook(35_985_600).orElseThrow().anchor());
    }

    @Test
    void theResultHasNoShownStageYet() {
        assertNull(cook(35_985_600).orElseThrow().shownStage());
    }

    @Test
    void aRottenSourceGivesNoResult() {
        assertTrue(cook(24 * HOUR).isEmpty());
        assertTrue(cook(30 * HOUR).isEmpty());
    }

    @Test
    void theResultRateIsTheRateOfThePlace() {
        SpoilData source = new SpoilData("raw", NOW - 12 * HOUR, 1.0, null);

        SpoilData result = CookPlanner.plan(source, RAW, "cooked", COOKED, NOW, 0.5).orElseThrow();

        assertEquals(0.5, result.rate());
    }
}
