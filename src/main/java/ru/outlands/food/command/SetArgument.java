package ru.outlands.food.command;

import java.util.Locale;
import ru.outlands.food.config.ConfigException;
import ru.outlands.food.config.PercentParser;
import ru.outlands.food.service.Spoilable;

/**
 * The argument of {@code /outlands-food set}: a stage id of the item's profile or a percentage.
 *
 * <p>A stage id means the start of that stage. A percentage uses the same parser as the configs
 * ({@link PercentParser}): {@code 8.3%} or {@code 8.3}, tenths of a percent; a decimal comma is accepted too. A stage
 * id wins over a percentage of the same text.
 */
public sealed interface SetArgument {

    /**
     * A valid argument.
     *
     * @param permille the requested progress, 0..1000
     */
    record Value(int permille) implements SetArgument {
    }

    /**
     * An argument that is neither a stage of the profile nor a percentage in 0..100.
     *
     * @param input the text as typed
     */
    record Invalid(String input) implements SetArgument {
    }

    /**
     * Parses the argument for one item.
     *
     * @param text      what the admin typed
     * @param spoilable the profile of the held item (its stage ids and thresholds)
     * @return the requested progress, or {@link Invalid}
     */
    static SetArgument parse(String text, Spoilable spoilable) {
        String trimmed = text.strip();
        String lower = trimmed.toLowerCase(Locale.ROOT);
        int stage = spoilable.stageIds().indexOf(lower);
        if (stage >= 0) {
            return new Value(spoilable.curve().stages().start(stage));
        }
        try {
            return new Value(PercentParser.parse(trimmed.replace(',', '.')).permille());
        } catch (ConfigException e) {
            return new Invalid(text);
        }
    }
}
