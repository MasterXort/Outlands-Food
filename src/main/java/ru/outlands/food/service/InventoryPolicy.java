package ru.outlands.food.service;

import org.bukkit.block.Container;
import org.bukkit.block.DoubleChest;
import org.bukkit.entity.Entity;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

/**
 * Which inventories may be marked and updated (spec 5.2): the player's own and vanilla containers, meaning a block
 * container, a double chest or an entity with an inventory. Windows of other plugins (custom holders) and the trade
 * window are left alone, which also keeps Shopkeepers' trade templates clean.
 */
public final class InventoryPolicy {

    private InventoryPolicy() {
    }

    /** Whether items of this inventory may be touched. */
    public static boolean allows(Inventory inventory) {
        if (inventory == null || isExcludedType(inventory.getType())) {
            return false;
        }
        InventoryHolder holder = inventory.getHolder(false);
        return holder instanceof Container || holder instanceof DoubleChest || holder instanceof Entity;
    }

    /**
     * Whether the stack on the player's cursor may be touched while this is the top inventory of their window. With
     * no window open the top inventory is the player's own crafting grid, and the cursor is still the player's.
     */
    public static boolean allowsCursor(Inventory top) {
        return top.getType() == InventoryType.CRAFTING || allows(top);
    }

    /** The trade window and the player's 2x2 crafting grid (with its result slot) are never touched. */
    private static boolean isExcludedType(InventoryType type) {
        return type == InventoryType.MERCHANT || type == InventoryType.CRAFTING;
    }
}
