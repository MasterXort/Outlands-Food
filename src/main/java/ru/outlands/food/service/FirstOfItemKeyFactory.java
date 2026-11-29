package ru.outlands.food.service;

import java.util.List;
import java.util.Optional;
import org.bukkit.inventory.ItemStack;
import ru.outlands.food.config.model.ItemKey;

/** Asks several factories in order and returns the first stack that one of them can build. */
public final class FirstOfItemKeyFactory implements ItemKeyFactory {

    private final List<ItemKeyFactory> factories;

    /**
     * Creates the factory.
     *
     * @param factories asked in this order
     */
    public FirstOfItemKeyFactory(List<ItemKeyFactory> factories) {
        this.factories = List.copyOf(factories);
    }

    @Override
    public Optional<ItemStack> create(ItemKey key) {
        for (ItemKeyFactory factory : factories) {
            Optional<ItemStack> item = factory.create(key);
            if (item.isPresent()) {
                return item;
            }
        }
        return Optional.empty();
    }
}
