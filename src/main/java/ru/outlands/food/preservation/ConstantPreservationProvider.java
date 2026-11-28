package ru.outlands.food.preservation;

import org.bukkit.inventory.Inventory;

/** Every place spoils food at the normal speed (rate 1.0). */
public final class ConstantPreservationProvider implements PreservationProvider {

    @Override
    public double rateFor(Inventory inventory) {
        return 1.0;
    }
}
