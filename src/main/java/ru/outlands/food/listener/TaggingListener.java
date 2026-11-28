package ru.outlands.food.listener;

import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.plugin.Plugin;
import ru.outlands.food.service.InspectOutcome;
import ru.outlands.food.service.InventoryPolicy;
import ru.outlands.food.service.PlayerScanner;
import ru.outlands.food.service.SpoilService;

/**
 * Triggers of {@code inspect} (spec 5.1): pickup, clicks, drags, opening a container, changing the hotbar slot and
 * joining. Eating (stage 5) and the periodic scan ({@link ru.outlands.food.task.PeriodicScanTask}) are separate.
 *
 * <p>Only the player's own inventory and vanilla containers are touched ({@link InventoryPolicy}).
 */
public final class TaggingListener implements Listener {

    private final Plugin plugin;
    private final SpoilService service;
    private final PlayerScanner scanner;

    /** Creates the listener. */
    public TaggingListener(Plugin plugin, SpoilService service, PlayerScanner scanner) {
        this.plugin = plugin;
        this.service = service;
        this.scanner = scanner;
    }

    /** A player picks up an item: mark it before it merges into a stack. */
    @EventHandler(ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        Item entity = event.getItem();
        ItemStack stack = entity.getItemStack();
        if (service.inspect(stack, player.getInventory()) == InspectOutcome.CHANGED) {
            entity.setItemStack(stack);
        }
    }

    /** A click: the clicked stack (in an allowed inventory) and the stack on the cursor. */
    @EventHandler(ignoreCancelled = true)
    public void onClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        Inventory clicked = event.getClickedInventory();
        if (clicked != null && InventoryPolicy.allows(clicked)) {
            ItemStack current = event.getCurrentItem();
            if (service.inspect(current, clicked) == InspectOutcome.CHANGED) {
                event.setCurrentItem(current);
            }
        }
        if (InventoryPolicy.allowsCursor(event.getView().getTopInventory())) {
            ItemStack cursor = event.getCursor();
            if (service.inspect(cursor, player.getInventory()) == InspectOutcome.CHANGED) {
                event.setCursor(cursor);
            }
        }
    }

    /** A drag spreads the cursor stack over slots; look at the result one tick later, when it has settled. */
    @EventHandler(ignoreCancelled = true)
    public void onDrag(InventoryDragEvent event) {
        if (event.getWhoClicked() instanceof Player player) {
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                if (player.isOnline()) {
                    scanner.scan(player);
                }
            });
        }
    }

    /** A container is opened: process its contents. */
    @EventHandler(ignoreCancelled = true)
    public void onOpen(InventoryOpenEvent event) {
        Inventory top = event.getInventory();
        if (InventoryPolicy.allows(top)) {
            service.inspectInventory(top);
        }
    }

    /** The hotbar slot changes: process the item that is about to be held. */
    @EventHandler(ignoreCancelled = true)
    public void onHeld(PlayerItemHeldEvent event) {
        PlayerInventory inventory = event.getPlayer().getInventory();
        ItemStack held = inventory.getItem(event.getNewSlot());
        if (service.inspect(held, inventory) == InspectOutcome.CHANGED) {
            inventory.setItem(event.getNewSlot(), held);
        }
    }

    /** A player joins: process the whole inventory. */
    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        scanner.scan(event.getPlayer());
    }
}
