package ru.outlands.food.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** Average of several ingredients followed by a one-stage rollback (spec 9.3, API {@code averageWithRollback}). */
class CraftPlannerRollbackTest {

    private static final long HOUR = 3_600_000L;
    private static final long NOW = 200 * HOUR;
    /** Stages: 0-10%, 10-50%, 50-100% of 10 hours. */
    private static final SpoilCurve CURVE = new SpoilCurve(10 * HOUR, StageBounds.of(100, 500, 1000), 1);

    private static Optional<SpoilData> plan(double rate, Ingredient... ingredients) {
        return CraftPlanner.planWithRollback(List.of(ingredients), "stew", CURVE, NOW, rate);
    }

    @Test
    void theAverageIsRolledBackOneStageKeepingItsRelativePosition() {
        // average 300 is in stage 1 (100..500) at relative position 0.5 -> stage 0 (0..100) at 50 permille = 30 min
        SpoilData result = plan(1.0, Ingredient.edible(200), Ingredient.edible(400)).orElseThrow();

        assertEquals(NOW - HOUR / 2, result.anchor());
        assertEquals("stew", result.profile());
        assertEquals(1.0, result.rate());
        assertEquals(null, result.shownStage());
    }

    @Test
    void anAverageInTheFirstStageIsNotRolledBack() {
        // 50 permille of 10 hours is 30 minutes
        SpoilData result = plan(1.0, Ingredient.edible(50)).orElseThrow();

        assertEquals(NOW - HOUR / 2, result.anchor());
    }

    @Test
    void theLastStageRollsBackIntoTheOneBeforeIt() {
        // average 750 is in stage 2 (500..1000) at position 0.5 -> stage 1 (100..500) at 300 permille = 3 hours
        SpoilData result = plan(1.0, Ingredient.edible(750)).orElseThrow();

        assertEquals(NOW - 3 * HOUR, result.anchor());
    }

    @Test
    void inedibleIngredientsAreNotCounted() {
        assertEquals(plan(1.0, Ingredient.edible(200), Ingredient.edible(400)),
                plan(1.0, Ingredient.edible(200), Ingredient.inedible(), Ingredient.edible(400)));
    }

    @Test
    void noEdibleIngredientGivesAFreshResult() {
        assertEquals(NOW, plan(1.0, Ingredient.inedible()).orElseThrow().anchor());
        assertEquals(NOW, plan(1.0).orElseThrow().anchor());
    }

    @Test
    void anAverageThatIsAlreadyRottenGivesNothing() {
        assertTrue(plan(1.0, Ingredient.edible(1000), Ingredient.edible(1200)).isEmpty());
    }

    @Test
    void rottenIngredientsPulledDownByFreshOnesAreStillCooked() {
        // (1000 + 0) / 2 = 500: stage 2, position 0 -> stage 1 start = 100 permille = 1 hour
        SpoilData result = plan(1.0, Ingredient.edible(1000), Ingredient.unmarked()).orElseThrow();

        assertEquals(NOW - HOUR, result.anchor());
    }

    @Test
    void theAnchorIsRoundedDownToTheBatch() {
        SpoilCurve batched = new SpoilCurve(10 * HOUR, StageBounds.of(100, 500, 1000), 30 * 60_000L);

        SpoilData result = CraftPlanner.planWithRollback(List.of(Ingredient.edible(300)), "stew", batched, NOW, 1.0)
                .orElseThrow();

        assertEquals(0, Math.floorMod(result.anchor(), 30 * 60_000L));
        assertTrue(result.anchor() <= NOW - HOUR / 2);
    }

    @Test
    void theRateOfThePlaceIsStored() {
        // age of 30 minutes at rate 2 is 15 minutes of elapsed time
        SpoilData result = plan(2.0, Ingredient.edible(300)).orElseThrow();

        assertEquals(2.0, result.rate());
        assertEquals(NOW - HOUR / 4, result.anchor());
    }

    @Test
    void aRateThatIsNotPositiveIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> plan(0.0, Ingredient.edible(300)));
    }
}
