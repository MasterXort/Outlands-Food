package ru.outlands.food.config;

import ru.outlands.food.config.model.ItemKey;

/**
 * Extension point: decides whether an item key refers to a real item.
 *
 * <p>The config loader only checks key <em>format</em> itself. Existence is delegated here, so the Nexo check can be
 * plugged in at stage 8: a Nexo-aware checker answers {@link ItemExistence#UNKNOWN} until
 * {@code NexoItemsLoadedEvent} fires and real answers afterwards; the configs are then reloaded (the event repeats
 * on {@code /nexo reload}).
 */
@FunctionalInterface
public interface ItemKeyChecker {

    /**
     * Checks one key.
     *
     * @param key key from a config
     * @return whether the item exists, is missing, or cannot be decided yet
     */
    ItemExistence check(ItemKey key);

    /**
     * A checker that checks nothing: every key is accepted.
     *
     * @return checker that always answers {@link ItemExistence#UNKNOWN}
     */
    static ItemKeyChecker formatOnly() {
        return key -> ItemExistence.UNKNOWN;
    }
}
