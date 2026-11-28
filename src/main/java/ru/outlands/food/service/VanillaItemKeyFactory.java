package ru.outlands.food.service;

import java.util.Locale;
import java.util.Optional;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import ru.outlands.food.config.model.ItemKey;

/** Builds vanilla ({@code minecraft:<id>}) items. A Nexo key gives empty until the Nexo stage. */
public final class VanillaItemKeyFactory implements ItemKeyFactory {

    @Override
    public Optional<ItemStack> create(ItemKey key) {
        if (key.namespace() != ItemKey.Namespace.MINECRAFT) {
            return Optional.empty();
        }
        Material material = Material.getMaterial(key.id().toUpperCase(Locale.ROOT));
        if (material == null || material.isLegacy() || !material.isItem() || material.isAir()) {
            return Optional.empty();
        }
        return Optional.of(new ItemStack(material));
    }
}
