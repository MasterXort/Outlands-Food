package ru.outlands.food.config.model;

import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import ru.outlands.food.config.ConfigException;

/**
 * Spoilage profile: which items spoil, how fast, through which stages and into what.
 *
 * @param id       profile id, unique across all profile files
 * @param items    item keys that use this profile (a key belongs to one profile only)
 * @param lifetime time from fresh to 100% spoilage
 * @param stages   resolved stage preset
 * @param rot      resolved rot group
 * @param batch    effective batch step: the profile's own value or the global default
 */
public record Profile(String id, List<ItemKey> items, Duration lifetime, StagePreset stages, RotGroup rot,
                      Duration batch) {

    /** Validates the fields and copies the item list. */
    public Profile {
        Checks.id(id, "profile");
        items = List.copyOf(items);
        if (items.isEmpty()) {
            throw new ConfigException("profile '" + id + "' has no items");
        }
        if (new HashSet<>(items).size() != items.size()) {
            throw new ConfigException("profile '" + id + "' lists the same item twice");
        }
        Checks.positive(lifetime, "profile '" + id + "': lifetime");
        Checks.positive(batch, "profile '" + id + "': batch");
    }
}
