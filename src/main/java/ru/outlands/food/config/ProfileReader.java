package ru.outlands.food.config;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.bukkit.configuration.ConfigurationSection;
import ru.outlands.food.config.model.ItemKey;
import ru.outlands.food.config.model.Profile;
import ru.outlands.food.config.model.RotGroup;
import ru.outlands.food.config.model.StagePreset;

/** Reads one profile entry of a {@code profiles/*.yml} file. */
final class ProfileReader {

    private final Map<String, StagePreset> presets;
    private final Map<String, RotGroup> rotGroups;
    private final ItemKeyChecker checker;
    private final Duration defaultBatch;

    ProfileReader(Map<String, StagePreset> presets, Map<String, RotGroup> rotGroups, ItemKeyChecker checker,
                  Duration defaultBatch) {
        this.presets = presets;
        this.rotGroups = rotGroups;
        this.checker = checker;
        this.defaultBatch = defaultBatch;
    }

    /**
     * Builds a profile from its config entry.
     *
     * @throws ConfigException if the entry is invalid; the message says why
     */
    Profile read(String id, Object value, java.util.function.Consumer<String> warn) {
        if (!(value instanceof ConfigurationSection section)) {
            throw new ConfigException("a profile must be a mapping (items, lifetime, stages, rot)");
        }
        Fields f = new Fields(section.getValues(false), "", warn);
        List<ItemKey> items = readItems(f);
        Duration lifetime = f.require("lifetime", DurationParser::parse);
        String presetId = f.requireText("stages");
        String rotId = f.requireText("rot");
        Optional<Duration> batch = f.optional("batch", DurationParser::parse);
        f.warnUnknownKeys();

        StagePreset preset = presets.get(presetId);
        if (preset == null) {
            throw new ConfigException("stage preset '" + presetId
                    + "' is not available (not defined in stages.yml, or it failed to load)");
        }
        RotGroup rot = rotGroups.get(rotId);
        if (rot == null) {
            throw new ConfigException("rot group '" + rotId
                    + "' is not available (not defined in rot_groups.yml, or it failed to load)");
        }
        for (ItemKey key : items) {
            if (checker.check(key) == ItemExistence.MISSING) {
                throw new ConfigException("item '" + key + "' does not exist");
            }
        }
        return new Profile(id, items, lifetime, preset, rot, batch.orElse(defaultBatch));
    }

    private static List<ItemKey> readItems(Fields f) {
        List<?> raw = f.requireList("items");
        List<ItemKey> items = new ArrayList<>();
        for (int i = 0; i < raw.size(); i++) {
            if (!(raw.get(i) instanceof String text)) {
                throw new ConfigException("items[" + (i + 1) + "] must be a text like minecraft:bread");
            }
            try {
                items.add(ItemKey.parse(text));
            } catch (ConfigException e) {
                throw new ConfigException("items[" + (i + 1) + "]: " + e.getMessage());
            }
        }
        return items;
    }
}
