package ru.outlands.food.config.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import ru.outlands.food.config.ConfigException;

class ItemKeyTest {

    @Test
    void parsesMinecraftKey() {
        ItemKey key = ItemKey.parse("minecraft:bread");
        assertEquals(ItemKey.Namespace.MINECRAFT, key.namespace());
        assertEquals("bread", key.id());
        assertEquals("minecraft:bread", key.toString());
    }

    @Test
    void parsesNexoKey() {
        ItemKey key = ItemKey.parse("nexo:rotten_scraps");
        assertEquals(ItemKey.Namespace.NEXO, key.namespace());
        assertEquals("rotten_scraps", key.id());
    }

    @Test
    void parsingTrimsWhitespace() {
        assertEquals(ItemKey.parse("minecraft:bread"), ItemKey.parse(" minecraft:bread "));
    }

    @Test
    void equalKeysAreEqual() {
        assertEquals(ItemKey.parse("nexo:a"), ItemKey.parse("nexo:a"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "bread", "minecraft:", ":bread", "other:bread", "Minecraft:bread",
            "minecraft:Bread", "minecraft:bread:extra", "minecraft:bre ad", "nexo:", "nexo:a b"})
    void rejectsInvalidKeys(String text) {
        assertThrows(ConfigException.class, () -> ItemKey.parse(text));
    }

    @Test
    void rejectsNull() {
        assertThrows(ConfigException.class, () -> ItemKey.parse(null));
    }
}
