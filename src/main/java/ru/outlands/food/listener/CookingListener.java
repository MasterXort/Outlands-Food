package ru.outlands.food.listener;

import org.bukkit.block.Furnace;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockCookEvent;
import org.bukkit.event.inventory.FurnaceSmeltEvent;
import org.bukkit.inventory.FurnaceInventory;
import org.bukkit.inventory.ItemStack;
import ru.outlands.food.service.CookingService;

/**
 * Cooking (spec 9.1). {@link FurnaceSmeltEvent} (furnace, smoker, blast furnace) is a {@link BlockCookEvent}, so one
 * handler covers it and the campfire.
 *
 * <p>[VERIFY on a server] that the output stack read from the furnace is the live stack that the game merges the result
 * into (see {@code HANDOFF-food.md}): the older mark is written onto it in place, the slot is never replaced.
 */
public final class CookingListener implements Listener {

    private final CookingService cooking;

    /** Creates the listener. */
    public CookingListener(CookingService cooking) {
        this.cooking = cooking;
    }

    /** Marks the result of a cooked item. Runs late so other plugins' result changes are seen. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onCook(BlockCookEvent event) {
        FurnaceInventory furnace = event instanceof FurnaceSmeltEvent
                && event.getBlock().getState(false) instanceof Furnace state ? state.getInventory() : null;
        ItemStack output = furnace == null ? null : furnace.getResult();
        CookingService.Outcome outcome = cooking.cook(event.getSource(), event.getResult(), furnace, output);
        if (outcome.cancelled()) {
            event.setCancelled(true);
        } else {
            event.setResult(outcome.result());
        }
    }
}
