package ru.outlands.food.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import ru.outlands.food.config.model.ItemKey;
import ru.outlands.food.config.model.Profile;
import ru.outlands.food.config.model.RotGroup;
import ru.outlands.food.config.model.Stage;
import ru.outlands.food.config.model.StagePreset;

class SpoilCurveAndIngredientTest {

    private static final StageBounds BOUNDS = StageBounds.of(500, 1000);

    @Test
    void curveRejectsNonPositiveLifetimeOrBatch() {
        assertThrows(IllegalArgumentException.class, () -> new SpoilCurve(0, BOUNDS, 1));
        assertThrows(IllegalArgumentException.class, () -> new SpoilCurve(-5, BOUNDS, 1));
        assertThrows(IllegalArgumentException.class, () -> new SpoilCurve(1000, BOUNDS, 0));
    }

    @Test
    void curveRejectsMissingStages() {
        assertThrows(NullPointerException.class, () -> new SpoilCurve(1000, null, 1));
    }

    @Test
    void curveIsBuiltFromAConfigProfile() {
        StagePreset preset = new StagePreset("p", List.of(
                new Stage("a", 500, "<green>a", 1.0, 1.0, List.of()),
                new Stage("b", 1000, "<red>b", 0.5, 0.5, List.of())));
        RotGroup rot = new RotGroup("r", ItemKey.parse("nexo:rotten"), Optional.empty(), false, 0.0);
        Profile profile = new Profile("bread", List.of(ItemKey.parse("minecraft:bread")), Duration.ofHours(24),
                preset, rot, Duration.ofMinutes(30));

        SpoilCurve curve = SpoilCurve.of(profile);

        assertEquals(24 * 3_600_000L, curve.lifetimeMs());
        assertEquals(30 * 60_000L, curve.batchMs());
        assertEquals(2, curve.stages().count());
    }

    @Test
    void ingredientFactories() {
        assertFalse(Ingredient.inedible().edible());
        assertTrue(Ingredient.edible(250).edible());
        assertEquals(250, Ingredient.edible(250).progressPermille());
        assertTrue(Ingredient.unmarked().edible());
        assertEquals(0, Ingredient.unmarked().progressPermille());
    }

    @Test
    void ingredientRejectsNegativeProgress() {
        assertThrows(IllegalArgumentException.class, () -> Ingredient.edible(-1));
    }
}
