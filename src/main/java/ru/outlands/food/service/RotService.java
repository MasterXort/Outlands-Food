package ru.outlands.food.service;

import io.papermc.paper.datacomponent.DataComponentTypes;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.logging.Logger;
import org.bukkit.Location;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import ru.outlands.food.config.model.ItemKey;
import ru.outlands.food.config.model.Profile;
import ru.outlands.food.config.model.RotGroup;
import ru.outlands.food.core.StackSplit;

/**
 * Turns rotten food into the rot item of its group, 1 to 1 (spec 8).
 *
 * <p>The rot item is built by the {@link ItemKeyFactory}. If it cannot be built (a {@code nexo:} key before the Nexo
 * stage, or a missing item), {@link #FALLBACK_ITEM} is used instead, so food never stays uneatable-and-stuck; a warning
 * is logged once per item. The rot item is made inedible (no {@code food} / {@code consumable}).
 *
 * <p>A stack larger than the rot item's maximum stack size is split: the first stack goes to the caller (it replaces
 * the food in its slot), the rest goes into the same inventory or, when it is full, is dropped at its location.
 */
public final class RotService {

    /** Used when the group's rot item cannot be built. Owner decision of stage 6. */
    public static final ItemKey FALLBACK_ITEM = new ItemKey(ItemKey.Namespace.MINECRAFT, "rotten_flesh");

    private final ItemKeyFactory factory;
    private final Logger logger;
    private final Set<ItemKey> warned = new HashSet<>();

    /** Creates the service. */
    public RotService(ItemKeyFactory factory, Logger logger) {
        this.factory = factory;
        this.logger = logger;
    }

    /**
     * Converts rotten food.
     *
     * @param food    the rotten stack; not modified
     * @param profile its profile
     * @param place   the inventory it lies in; receives the part that does not fit into one rot stack. May be
     *                {@code null} (campfire): then a stack that needs splitting is left alone
     * @return the rot stack to put in place of the food, or empty if nothing can be built (the food is left alone)
     */
    public Optional<ItemStack> convert(ItemStack food, Profile profile, Inventory place) {
        Optional<ItemStack> prototype = rotPrototype(profile.rot());
        if (prototype.isEmpty()) {
            return Optional.empty();
        }
        List<Integer> parts = StackSplit.split(food.getAmount(), Math.max(1, prototype.get().getMaxStackSize()));
        if (parts.isEmpty()) {
            return Optional.empty();
        }
        Location where = place == null ? null : place.getLocation();
        if (parts.size() > 1 && (where == null || where.getWorld() == null)) {
            logger.warning("Cannot place the overflow of " + food.getAmount() + " rot items: the inventory has no"
                    + " location. The food was left as it is.");
            return Optional.empty();
        }
        List<ItemStack> overflow = new ArrayList<>();
        for (int i = 1; i < parts.size(); i++) {
            overflow.add(stackOf(prototype.get(), parts.get(i)));
        }
        deliver(overflow, place, where);
        return Optional.of(stackOf(prototype.get(), parts.get(0)));
    }

    /** The rot item of a group (or the fallback), inedible, amount 1. Empty if even the fallback cannot be built. */
    Optional<ItemStack> rotPrototype(RotGroup group) {
        Optional<ItemStack> item = factory.create(group.item());
        if (item.isEmpty()) {
            warnOnce(group.item());
            item = factory.create(FALLBACK_ITEM);
        }
        item.ifPresent(RotService::makeInedible);
        return item;
    }

    private static void makeInedible(ItemStack item) {
        item.unsetData(DataComponentTypes.FOOD);
        item.unsetData(DataComponentTypes.CONSUMABLE);
    }

    private static ItemStack stackOf(ItemStack prototype, int amount) {
        ItemStack stack = prototype.clone();
        stack.setAmount(amount);
        return stack;
    }

    private static void deliver(List<ItemStack> overflow, Inventory place, Location where) {
        if (overflow.isEmpty()) {
            return;
        }
        for (ItemStack left : place.addItem(overflow.toArray(ItemStack[]::new)).values()) {
            where.getWorld().dropItemNaturally(where, left);
        }
    }

    private void warnOnce(ItemKey key) {
        if (warned.add(key)) {
            logger.warning("Rot item '" + key + "' cannot be created yet, using " + FALLBACK_ITEM + " instead.");
        }
    }
}
