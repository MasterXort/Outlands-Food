package ru.outlands.food.config;

import java.util.Locale;
import org.bukkit.Material;
import ru.outlands.food.config.model.ItemKey;

/**
 * Checks vanilla keys against Bukkit's {@link Material} list. Nexo keys are {@link ItemExistence#UNKNOWN}: the Nexo
 * check is plugged in at the Nexo stage.
 */
public final class BukkitItemKeyChecker implements ItemKeyChecker {

    @Override
    public ItemExistence check(ItemKey key) {
        if (key.namespace() != ItemKey.Namespace.MINECRAFT) {
            return ItemExistence.UNKNOWN;
        }
        Material material = Material.getMaterial(key.id().toUpperCase(Locale.ROOT));
        return material != null && !material.isLegacy() && material.isItem()
                ? ItemExistence.EXISTS : ItemExistence.MISSING;
    }
}
