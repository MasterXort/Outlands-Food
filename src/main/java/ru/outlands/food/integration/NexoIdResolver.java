package ru.outlands.food.integration;

import org.bukkit.inventory.ItemStack;

/**
 * Finds the Nexo id of an item. The real implementation ({@code NexoItems.idFromItem}) arrives with the Nexo stage;
 * until then {@link #NONE} is used.
 */
@FunctionalInterface
public interface NexoIdResolver {

    /** Resolver for a server without Nexo support: no item is a Nexo item. */
    NexoIdResolver NONE = item -> null;

    /** Nexo id of the item, or {@code null} if it is not a Nexo item. */
    String idOf(ItemStack item);
}
