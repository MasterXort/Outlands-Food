package ru.outlands.food.service;

import java.util.Optional;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

/** Takes one item out of a player's hand and gives something back (rot emptying and composting, spec 8). */
public final class HandExchange {

    private HandExchange() {
    }

    /**
     * Takes one item from the stack in a hand. If that was the last one, the hand gets {@code returned} directly;
     * otherwise {@code returned} goes into the inventory, or is dropped at the player when there is no room.
     *
     * @param player   the player
     * @param hand     the hand holding the stack
     * @param returned what the player gets back, if anything
     * @return whether an item was taken (false if the hand was empty)
     */
    public static boolean takeOne(Player player, EquipmentSlot hand, Optional<ItemStack> returned) {
        PlayerInventory inventory = player.getInventory();
        ItemStack live = inventory.getItem(hand);
        if (live == null || live.isEmpty()) {
            return false;
        }
        if (live.getAmount() == 1) {
            if (returned.isPresent()) {
                inventory.setItem(hand, returned.get());
            } else {
                inventory.setItem(hand, null);
            }
            return true;
        }
        live.setAmount(live.getAmount() - 1);
        inventory.setItem(hand, live);
        returned.ifPresent(item -> giveOrDrop(player, item));
        return true;
    }

    private static void giveOrDrop(Player player, ItemStack item) {
        Location where = player.getLocation();
        for (ItemStack left : player.getInventory().addItem(item).values()) {
            where.getWorld().dropItemNaturally(where, left);
        }
    }
}
