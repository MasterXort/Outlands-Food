package ru.outlands.food.core;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import ru.outlands.food.config.model.StageEffect;

/**
 * Arithmetic of the food components (spec 7.1), with no Bukkit types so it can be unit-tested.
 * Base values always come from the item prototype, never from the stack in hand.
 */
public final class FoodMath {

    private static final long MILLIS_PER_TICK = 50;

    private FoodMath() {
    }

    /**
     * Nutrition of a stage: {@code max(0, round(base * multiplier))}, halves round up.
     *
     * @param base       nutrition of the prototype
     * @param multiplier {@code food} of the stage
     * @return whole nutrition points, never negative
     */
    public static int nutrition(int base, double multiplier) {
        long value = Math.round(base * multiplier);
        return (int) Math.max(0, Math.min(value, Integer.MAX_VALUE));
    }

    /**
     * Saturation of a stage: {@code base * multiplier}, not rounded.
     *
     * @param base       saturation of the prototype
     * @param multiplier {@code saturation} of the stage
     * @return the saturation, never negative
     */
    public static float saturation(float base, double multiplier) {
        return (float) Math.max(0.0, base * multiplier);
    }

    /**
     * Converts an effect duration to game ticks, rounding a partial tick up.
     *
     * @param duration positive duration
     * @return ticks, at least 1 and at most {@link Integer#MAX_VALUE}
     * @throws IllegalArgumentException if the duration is not positive
     */
    public static int durationTicks(Duration duration) {
        if (duration.isZero() || duration.isNegative()) {
            throw new IllegalArgumentException("duration must be positive, got " + duration);
        }
        long millis;
        try {
            millis = duration.toMillis();
        } catch (ArithmeticException e) {
            return Integer.MAX_VALUE;
        }
        long ticks = (millis + MILLIS_PER_TICK - 1) / MILLIS_PER_TICK;
        return (int) Math.max(1, Math.min(ticks, Integer.MAX_VALUE));
    }

    /**
     * Splits stage effects into groups that share a probability, in order of first appearance. Effects that can
     * never fire (probability 0) are dropped.
     *
     * @param effects effects of a stage
     * @return groups, each ready to become one {@code apply_effects} consume effect
     */
    public static List<EffectGroup> groupByProbability(List<StageEffect> effects) {
        Map<Double, List<StageEffect>> byProbability = new LinkedHashMap<>();
        for (StageEffect effect : effects) {
            if (effect.probability() > 0.0) {
                byProbability.computeIfAbsent(effect.probability(), p -> new ArrayList<>()).add(effect);
            }
        }
        List<EffectGroup> groups = new ArrayList<>();
        byProbability.forEach((probability, list) -> groups.add(new EffectGroup(probability, list)));
        return groups;
    }
}
