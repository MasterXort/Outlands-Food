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
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.plugin.Plugin;
import ru.outlands.food.service.InventoryPolicy;
import ru.outlands.food.service.PlayerScanner;
import ru.outlands.food.service.SpoilService;
import ru.outlands.food.service.StackSlot;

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
        service.inspect(StackSlot.of(entity::getItemStack, entity::setItemStack), player.getInventory());
    }

    /** A click: the clicked stack (in an allowed inventory) and the stack on the cursor. */
    @EventHandler(ignoreCancelled = true)
    public void onClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        Inventory clicked = event.getClickedInventory();
        if (clicked != null && InventoryPolicy.allows(clicked)) {
            service.inspect(StackSlot.of(event::getCurrentItem, event::setCurrentItem), clicked);
        }
        if (InventoryPolicy.allowsCursor(event.getView().getTopInventory())) {
            service.inspect(StackSlot.of(event::getCursor, event::setCursor), player.getInventory());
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
        service.inspect(StackSlot.of(inventory, event.getNewSlot()), inventory);
    }

    /** A player joins: process the whole inventory. */
    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        scanner.scan(event.getPlayer());
    }
}
