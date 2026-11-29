package ru.outlands.food.listener;

import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.inventory.CraftingInventory;
import org.bukkit.inventory.ItemStack;
import ru.outlands.food.service.CraftingService;

/**
 * Crafting (spec 9.2).
 *
 * <ul>
 *   <li>{@link PrepareItemCraftEvent}: the result in the grid gets the averaged mark. The game recomputes the result
 *       again for every craft of a shift-click, so each of them is marked from the ingredients that are left.
 *   <li>{@link CraftItemEvent}: a safety net. If the result being taken is not the marked one (the preview was
 *       missed or the batch changed meanwhile), it is replaced by the marked one.
 * </ul>
 *
 * <p>[VERIFY on a server] that {@code CraftingInventory.setResult} in the prepare event and {@code setCurrentItem} in
 * the craft event reach the stack that the player takes, also for shift-click (see {@code HANDOFF-food.md}).
 */
public final class CraftingListener implements Listener {

    private final CraftingService crafting;

    /** Creates the listener. */
    public CraftingListener(CraftingService crafting) {
        this.crafting = crafting;
    }

    /** Preview: puts the marked result into the grid. */
    @EventHandler(priority = EventPriority.HIGH)
    public void onPrepare(PrepareItemCraftEvent event) {
        CraftingInventory inventory = event.getInventory();
        ItemStack result = inventory.getResult();
        if (event.getRecipe() == null || event.isRepair() || result == null || result.isEmpty()) {
            return;
        }
        crafting.markedResult(result, inventory.getMatrix(), inventory).ifPresent(inventory::setResult);
    }

    /** Commit: makes sure the item that is taken carries the mark worked out from the ingredients. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onCraft(CraftItemEvent event) {
        ItemStack current = event.getCurrentItem();
        if (current == null || current.isEmpty()) {
            return;
        }
        CraftingInventory inventory = event.getInventory();
        crafting.markedResult(current, inventory.getMatrix(), inventory)
                .filter(marked -> !marked.isSimilar(current))
                .ifPresent(event::setCurrentItem);
    }
}
