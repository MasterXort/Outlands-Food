package ru.outlands.food.preservation;

import org.bukkit.inventory.Inventory;

/**
 * Tells how fast food spoils in a place (spec 3.2). Fridges, cellars and ice plug in here later.
 */
public interface PreservationProvider {

    /**
     * Spoilage rate of food lying in an inventory: 1.0 is normal, below 1.0 is slower. It must be finite and
     * positive; frozen food (rate 0) is a later feature.
     *
     * @param inventory the inventory the item is in, may be {@code null} when the place is unknown
     */
    double rateFor(Inventory inventory);
}
