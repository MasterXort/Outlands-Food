package ru.outlands.food.config.model;

import java.util.List;
import ru.outlands.food.config.ConfigException;

/**
 * One spoilage stage of a preset.
 *
 * @param id              stage id, unique inside the preset
 * @param untilPermille   the stage lasts until this share of the lifetime, in permille (8.3% is 83), 1..1000
 * @param display         MiniMessage text shown as the last lore line
 * @param foodMultiplier  multiplier of the item's base nutrition
 * @param saturationMultiplier multiplier of the item's base saturation
 * @param effects         effects applied on eating, may be empty
 */
public record Stage(String id, int untilPermille, String display, double foodMultiplier,
                    double saturationMultiplier, List<StageEffect> effects) {

    /** Validates the fields and copies the effect list. */
    public Stage {
        Checks.id(id, "stage");
        if (untilPermille < 1 || untilPermille > 1000) {
            throw new ConfigException("stage '" + id + "': 'until' must be in (0%, 100%], got " + untilPermille / 10.0
                    + "%");
        }
        if (display == null || display.isBlank()) {
            throw new ConfigException("stage '" + id + "': 'display' is empty");
        }
        Checks.nonNegative(foodMultiplier, "stage '" + id + "': food");
        Checks.nonNegative(saturationMultiplier, "stage '" + id + "': saturation");
        effects = List.copyOf(effects);
    }
}
