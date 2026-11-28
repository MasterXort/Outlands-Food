package ru.outlands.food.service;

import java.util.HashMap;
import java.util.Map;
import org.bukkit.NamespacedKey;
import org.bukkit.plugin.Plugin;
import ru.outlands.food.core.PdcCodec;

/** The plugin's PDC keys, created once: the namespace is the plugin's ({@code outlands-food}). */
final class TagKeys {

    private final Map<String, NamespacedKey> keys = new HashMap<>();

    TagKeys(Plugin plugin) {
        for (String name : new String[] {PdcCodec.KEY_DATA_VERSION, PdcCodec.KEY_PROFILE, PdcCodec.KEY_ANCHOR,
                PdcCodec.KEY_RATE, PdcCodec.KEY_SHOWN_STAGE, PdcCodec.KEY_FROZEN_AGE}) {
            keys.put(name, new NamespacedKey(plugin, name));
        }
    }

    NamespacedKey key(String name) {
        NamespacedKey key = keys.get(name);
        if (key == null) {
            throw new IllegalArgumentException("not a plugin key: " + name);
        }
        return key;
    }
}
