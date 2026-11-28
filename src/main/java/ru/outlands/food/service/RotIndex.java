package ru.outlands.food.service;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import ru.outlands.food.config.FoodConfig;
import ru.outlands.food.config.model.ItemKey;
import ru.outlands.food.config.model.RotGroup;

/** Finds the rot group a rot item belongs to, by the item key of the rot item. Immutable. */
public final class RotIndex {

    private final Map<ItemKey, RotGroup> byItem;

    private RotIndex(Map<ItemKey, RotGroup> byItem) {
        this.byItem = byItem;
    }

    /** Indexes the groups of a config. If two groups share an item, the first in config order wins. */
    public static RotIndex of(FoodConfig config) {
        Map<ItemKey, RotGroup> byItem = new LinkedHashMap<>();
        for (RotGroup group : config.rotGroups().values()) {
            byItem.putIfAbsent(group.item(), group);
        }
        return new RotIndex(Map.copyOf(byItem));
    }

    /** The group whose rot item has this key, or empty if the key is not a rot item. */
    public Optional<RotGroup> groupOf(ItemKey key) {
        return Optional.ofNullable(byItem.get(key));
    }
}
