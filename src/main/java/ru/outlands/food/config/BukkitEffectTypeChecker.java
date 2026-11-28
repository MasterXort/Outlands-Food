package ru.outlands.food.config;

import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.potion.PotionEffectType;

/** Looks effect types up in Bukkit's registry. A key without a namespace means {@code minecraft:}. */
public final class BukkitEffectTypeChecker implements EffectTypeChecker {

    @Override
    public boolean exists(String type) {
        return find(type) != null;
    }

    /**
     * Resolves an effect type key from a config.
     *
     * @param type e.g. {@code hunger} or {@code minecraft:hunger}
     * @return the effect type, or {@code null} if there is none
     */
    public static PotionEffectType find(String type) {
        NamespacedKey key = type.indexOf(':') < 0 ? NamespacedKey.minecraft(type) : NamespacedKey.fromString(type);
        return key == null ? null : Registry.EFFECT.get(key);
    }
}
