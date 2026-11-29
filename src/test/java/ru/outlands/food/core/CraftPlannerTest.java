package ru.outlands.food.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

class CraftPlannerTest {

    private static final long HOUR = 3_600_000L;
    private static final long NOW = 200 * HOUR;
    private static final SpoilCurve CURVE = new SpoilCurve(24 * HOUR, StageBounds.of(83, 750, 917, 1000), 1);

    private static SpoilData plan(Ingredient... ingredients) {
        return CraftPlanner.plan(List.of(ingredients), "stew", CURVE, NOW, 1.0);
    }

    @Test
    void theResultIsTheAverageOfTheEdibleIngredients() {
        // 200 and 600 permille average 400: 40% of 24h = 9.6h
        SpoilData result = plan(Ingredient.edible(200), Ingredient.edible(600));

        assertEquals(NOW - 34_560_000, result.anchor());
        assertEquals("stew", result.profile());
        assertEquals(1.0, result.rate());
    }

    @Test
    void inedibleIngredientsAreNotCounted() {
        SpoilData withBowl = plan(Ingredient.edible(200), Ingredient.inedible(), Ingredient.edible(600));
        SpoilData without = plan(Ingredient.edible(200), Ingredient.edible(600));

        assertEquals(without, withBowl);
    }

    @Test
    void anUnmarkedIngredientCountsAsFresh() {
        // (600 + 0) / 2 = 300
        SpoilData result = plan(Ingredient.edible(600), Ingredient.unmarked());

        assertEquals(NOW - 25_920_000, result.anchor());
    }

    @Test
    void noEdibleIngredientGivesAFreshResult() {
        assertEquals(NOW, plan(Ingredient.inedible(), Ingredient.inedible()).anchor());
        assertEquals(NOW, plan().anchor());
    }

    @Test
    void theAnchorIsRoundedDownToTheBatch() {
        SpoilCurve batched = new SpoilCurve(24 * HOUR, StageBounds.of(83, 750, 917, 1000), 30 * 60_000L);

        SpoilData result = CraftPlanner.plan(List.of(Ingredient.edible(400)), "stew", batched, NOW, 1.0);

        assertEquals(0, Math.floorMod(result.anchor(), 30 * 60_000L));
    }

    @Test
    void theRateOfThePlaceIsStored() {
        SpoilData result = CraftPlanner.plan(List.of(Ingredient.edible(500)), "stew", CURVE, NOW, 2.0);

        assertEquals(2.0, result.rate());
        // 50% of 24h = 12h of age at rate 2 is 6h of elapsed time
        assertEquals(NOW - 6 * HOUR, result.anchor());
    }
}
