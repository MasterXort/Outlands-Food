package ru.outlands.food.config;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import ru.outlands.food.config.model.ItemKey;
import ru.outlands.food.config.model.Profile;
import ru.outlands.food.config.model.RotGroup;
import ru.outlands.food.config.model.Settings;
import ru.outlands.food.config.model.StagePreset;

/**
 * Everything that was loaded successfully from the config files. Immutable.
 *
 * @param settings     general settings
 * @param presets      stage presets by id
 * @param rotGroups    rot groups by id
 * @param profiles     profiles by id
 * @param profilesByItem profile of every item key (each key belongs to exactly one profile)
 */
public record FoodConfig(Settings settings, Map<String, StagePreset> presets, Map<String, RotGroup> rotGroups,
                         Map<String, Profile> profiles, Map<ItemKey, Profile> profilesByItem) {

    /** Copies the maps into unmodifiable ones. */
    public FoodConfig {
        presets = Collections.unmodifiableMap(new LinkedHashMap<>(presets));
        rotGroups = Collections.unmodifiableMap(new LinkedHashMap<>(rotGroups));
        profiles = Collections.unmodifiableMap(new LinkedHashMap<>(profiles));
        profilesByItem = Collections.unmodifiableMap(new LinkedHashMap<>(profilesByItem));
    }

    /**
     * Finds the profile of an item. A Nexo item never falls back to the profile of its base material: only an exact
     * key matches.
     *
     * @param key item key
     * @return the profile, or empty if the item does not spoil
     */
    public Optional<Profile> profileFor(ItemKey key) {
        return Optional.ofNullable(profilesByItem.get(key));
    }
}
