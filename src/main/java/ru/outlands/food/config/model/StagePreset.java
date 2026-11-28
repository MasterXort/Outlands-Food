package ru.outlands.food.config.model;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import ru.outlands.food.config.ConfigException;
import ru.outlands.food.config.PercentParser;

/**
 * An ordered list of stages shared by many profiles.
 *
 * <p>Invariants (checked on construction): at least one stage, unique stage ids, thresholds strictly increasing,
 * the last threshold is exactly 100%.
 *
 * @param id     preset id
 * @param stages stages in order, from the freshest to the most spoiled
 */
public record StagePreset(String id, List<Stage> stages) {

    /** Validates the preset and copies the stage list. */
    public StagePreset {
        Checks.id(id, "preset");
        stages = List.copyOf(stages);
        if (stages.isEmpty()) {
            throw new ConfigException("preset '" + id + "' has no stages");
        }
        Set<String> ids = new HashSet<>();
        int previous = 0;
        for (Stage stage : stages) {
            if (!ids.add(stage.id())) {
                throw new ConfigException("preset '" + id + "': stage id '" + stage.id() + "' is used twice");
            }
            if (stage.untilPermille() <= previous) {
                throw new ConfigException("preset '" + id + "': stage '" + stage.id() + "' ends at "
                        + PercentParser.format(stage.untilPermille()) + ", which is not after the previous "
                        + PercentParser.format(previous) + " (thresholds must strictly increase)");
            }
            previous = stage.untilPermille();
        }
        if (previous != 1000) {
            throw new ConfigException("preset '" + id + "': the last stage must end at 100%, but it ends at "
                    + PercentParser.format(previous));
        }
    }
}
