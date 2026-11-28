package ru.outlands.food.service;

import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

/**
 * Inspects everything a player holds: the whole inventory, the offhand, the cursor and the container the player has
 * open (spec 5.1), where the policy allows it.
 */
public final class PlayerScanner {

    private final SpoilService service;

    /** Creates a scanner over a service. */
    public PlayerScanner(SpoilService service) {
        this.service = service;
    }

    /**
     * Inspects the player's items.
     *
     * @return how many stacks were changed
     */
    public int scan(Player player) {
        PlayerInventory own = player.getInventory();
        int changed = service.inspectInventory(own);
        Inventory top = player.getOpenInventory().getTopInventory();
        if (InventoryPolicy.allows(top)) {
            changed += service.inspectInventory(top);
        }
        if (InventoryPolicy.allowsCursor(top)) {
            changed += inspectCursor(player, own);
        }
        return changed;
    }

    /**
     * Inspects the item on the cursor and puts it back when changed.
     *
     * @return 1 if the cursor stack was changed, otherwise 0
     */
    public int inspectCursor(Player player, Inventory place) {
        ItemStack cursor = player.getItemOnCursor();
        if (service.inspect(cursor, place) == InspectOutcome.CHANGED) {
            player.setItemOnCursor(cursor);
            return 1;
        }
        return 0;
    }
}
