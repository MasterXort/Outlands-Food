package ru.outlands.food.service;

import java.util.function.Consumer;
import java.util.function.Supplier;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

/**
 * A place that holds one stack and can take a replacement: an inventory slot, a hand, the cursor, the stack of an item
 * entity or of a click event. {@link SpoilService#inspect(StackSlot, Inventory)} uses it to put a changed stack back and
 * to swap rotten food for rot.
 */
public interface StackSlot {

    /** The stack in the slot; may be {@code null} or empty. */
    ItemStack get();

    /** Puts a stack into the slot, replacing what was there. */
    void set(ItemStack stack);

    /** A slot made of two accessors, e.g. an event's {@code getCurrentItem} / {@code setCurrentItem}. */
    static StackSlot of(Supplier<ItemStack> getter, Consumer<ItemStack> setter) {
        return new StackSlot() {
            @Override
            public ItemStack get() {
                return getter.get();
            }

            @Override
            public void set(ItemStack stack) {
                setter.accept(stack);
            }
        };
    }

    /** One slot of an inventory, by index. */
    static StackSlot of(Inventory inventory, int index) {
        return new StackSlot() {
            @Override
            public ItemStack get() {
                return inventory.getItem(index);
            }

            @Override
            public void set(ItemStack stack) {
                inventory.setItem(index, stack);
            }
        };
    }

    /** The hand (or other equipment slot) of a player. */
    static StackSlot hand(PlayerInventory inventory, EquipmentSlot slot) {
        return new StackSlot() {
            @Override
            public ItemStack get() {
                return inventory.getItem(slot);
            }

            @Override
            public void set(ItemStack stack) {
                inventory.setItem(slot, stack);
            }
        };
    }
}
