package ru.outlands.food.config.model;

import java.time.Duration;
import java.util.regex.Pattern;
import ru.outlands.food.config.ConfigException;

/**
 * A potion effect applied when a stage's food is eaten.
 *
 * <p>The type is kept as text: it is resolved to a real effect type at the food-component stage, so this model has
 * no Bukkit dependency.
 *
 * @param type        effect type key, e.g. {@code hunger} or {@code minecraft:hunger}
 * @param level       human-readable level, 1 = effect I (amplifier 0)
 * @param duration    effect duration
 * @param probability chance 0.0..1.0 that the effect is applied
 */
public record StageEffect(String type, int level, Duration duration, double probability) {

    private static final Pattern TYPE = Pattern.compile("(?:[a-z0-9_.-]+:)?[a-z0-9_./-]+");

    /** Validates the fields. */
    public StageEffect {
        if (type == null || !TYPE.matcher(type).matches()) {
            throw new ConfigException("effect type '" + type + "' is invalid (expected e.g. hunger or minecraft:hunger)");
        }
        if (level < 1) {
            throw new ConfigException("effect level must be >= 1 (level 1 = effect I), got " + level);
        }
        Checks.positive(duration, "effect duration");
        Checks.probability(probability, "effect probability");
    }

    /** Amplifier for the game: level 1 is amplifier 0. */
    public int amplifier() {
        return level - 1;
    }
}
