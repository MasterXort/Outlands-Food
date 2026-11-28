package ru.outlands.food.service;

import java.util.Optional;
import org.bukkit.inventory.ItemStack;
import ru.outlands.food.config.model.ItemKey;

/**
 * Builds a fresh stack (amount 1) of an item named by a config key. Used for rot items and {@code empty_into} items.
 * The Nexo stage adds an implementation that can build {@code nexo:<id>} items.
 */
public interface ItemKeyFactory {

    /**
     * Creates the item.
     *
     * @param key item key from a config
     * @return a new stack of amount 1, or empty if this factory cannot build that item
     */
    Optional<ItemStack> create(ItemKey key);
}
