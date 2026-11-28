package ru.outlands.food.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;
import ru.outlands.food.config.model.StageEffect;

class FoodMathTest {

    // ---- nutrition: max(0, round(base * food)) ----

    @Test
    void nutritionScalesAndRoundsHalfUp() {
        assertEquals(6, FoodMath.nutrition(6, 1.0));
        assertEquals(3, FoodMath.nutrition(6, 0.5));
        assertEquals(3, FoodMath.nutrition(5, 0.5)); // 2.5 -> 3
        assertEquals(1, FoodMath.nutrition(8, 0.1)); // 0.8 -> 1
        assertEquals(1, FoodMath.nutrition(5, 0.1)); // 0.5 -> 1
        assertEquals(0, FoodMath.nutrition(4, 0.1)); // 0.4 -> 0
    }

    @Test
    void nutritionOfZeroMultiplierOrZeroBaseIsZero() {
        assertEquals(0, FoodMath.nutrition(6, 0.0));
        assertEquals(0, FoodMath.nutrition(0, 1.0));
    }

    @Test
    void nutritionNeverGoesNegative() {
        assertEquals(0, FoodMath.nutrition(-3, 1.0));
        assertEquals(0, FoodMath.nutrition(6, -1.0));
    }

    @Test
    void nutritionAboveOneMultiplies() {
        assertEquals(9, FoodMath.nutrition(6, 1.5));
    }

    // ---- saturation: base * multiplier, no rounding ----

    @Test
    void saturationIsScaledWithoutRounding() {
        assertEquals(12.8f, FoodMath.saturation(12.8f, 1.0), 1e-6f);
        assertEquals(6.4f, FoodMath.saturation(12.8f, 0.5), 1e-6f);
        assertEquals(1.28f, FoodMath.saturation(12.8f, 0.1), 1e-5f);
        assertEquals(0f, FoodMath.saturation(12.8f, 0.0), 0f);
    }

    @Test
    void saturationNeverGoesNegative() {
        assertEquals(0f, FoodMath.saturation(-1f, 1.0), 0f);
        assertEquals(0f, FoodMath.saturation(4f, -2.0), 0f);
    }

    // ---- duration -> ticks ----

    @Test
    void durationIsConvertedToTicks() {
        assertEquals(3600, FoodMath.durationTicks(Duration.ofMinutes(3)));
        assertEquals(20, FoodMath.durationTicks(Duration.ofSeconds(1)));
        assertEquals(1, FoodMath.durationTicks(Duration.ofMillis(50)));
    }

    @Test
    void partialTickRoundsUpAndNeverBelowOne() {
        assertEquals(2, FoodMath.durationTicks(Duration.ofMillis(51)));
        assertEquals(1, FoodMath.durationTicks(Duration.ofMillis(1)));
    }

    @Test
    void hugeDurationIsCappedToIntRange() {
        assertEquals(Integer.MAX_VALUE, FoodMath.durationTicks(Duration.ofDays(365L * 10_000)));
    }

    @Test
    void nonPositiveDurationIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> FoodMath.durationTicks(Duration.ZERO));
        assertThrows(IllegalArgumentException.class, () -> FoodMath.durationTicks(Duration.ofSeconds(-1)));
    }

    // ---- level: human-readable 1 = amplifier 0 ----

    @Test
    void levelOneIsAmplifierZero() {
        assertEquals(0, new StageEffect("hunger", 1, Duration.ofMinutes(3), 1.0).amplifier());
        assertEquals(4, new StageEffect("hunger", 5, Duration.ofMinutes(3), 1.0).amplifier());
    }

    // ---- grouping by probability (apply_effects carries one probability for a list) ----

    private static StageEffect effect(String type, double probability) {
        return new StageEffect(type, 1, Duration.ofSeconds(10), probability);
    }

    @Test
    void noEffectsGiveNoGroups() {
        assertEquals(List.of(), FoodMath.groupByProbability(List.of()));
    }

    @Test
    void equalProbabilitiesShareOneGroupInOrder() {
        List<EffectGroup> groups = FoodMath.groupByProbability(
                List.of(effect("hunger", 1.0), effect("nausea", 1.0)));
        assertEquals(1, groups.size());
        assertEquals(1.0, groups.get(0).probability());
        assertEquals(List.of("hunger", "nausea"), groups.get(0).effects().stream().map(StageEffect::type).toList());
    }

    @Test
    void differentProbabilitiesSplitKeepingFirstAppearanceOrder() {
        List<EffectGroup> groups = FoodMath.groupByProbability(List.of(
                effect("hunger", 0.5), effect("nausea", 1.0), effect("poison", 0.5)));
        assertEquals(2, groups.size());
        assertEquals(0.5, groups.get(0).probability());
        assertEquals(List.of("hunger", "poison"), groups.get(0).effects().stream().map(StageEffect::type).toList());
        assertEquals(1.0, groups.get(1).probability());
        assertEquals(List.of("nausea"), groups.get(1).effects().stream().map(StageEffect::type).toList());
    }

    @Test
    void zeroProbabilityEffectsAreDropped() {
        List<EffectGroup> groups = FoodMath.groupByProbability(
                List.of(effect("hunger", 0.0), effect("nausea", 1.0)));
        assertEquals(1, groups.size());
        assertEquals(List.of("nausea"), groups.get(0).effects().stream().map(StageEffect::type).toList());
    }
}
