package ru.outlands.food.service;

import com.nexomc.nexo.api.NexoItems;
import com.nexomc.nexo.items.ItemBuilder;
import java.util.Optional;
import org.bukkit.inventory.ItemStack;
import ru.outlands.food.config.model.ItemKey;

/**
 * Builds Nexo ({@code nexo:<id>}) items. Uses Nexo classes, so it must only be created when the Nexo plugin is
 * enabled (see {@link ru.outlands.food.integration.NexoSupport}).
 */
public final class NexoItemKeyFactory implements ItemKeyFactory {

    @Override
    public Optional<ItemStack> create(ItemKey key) {
        if (key.namespace() != ItemKey.Namespace.NEXO) {
            return Optional.empty();
        }
        ItemBuilder builder = NexoItems.itemFromId(key.id());
        if (builder == null) {
            return Optional.empty();
        }
        ItemStack item = builder.build();
        if (item == null || item.getType().isAir()) {
            return Optional.empty();
        }
        item.setAmount(1);
        return Optional.of(item);
    }
}
