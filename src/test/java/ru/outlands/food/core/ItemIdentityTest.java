package ru.outlands.food.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import org.junit.jupiter.api.Test;
import ru.outlands.food.config.model.ItemKey;

class ItemIdentityTest {

    @Test
    void vanillaItemUsesMaterialKey() {
        assertEquals(new ItemKey(ItemKey.Namespace.MINECRAFT, "bread"), ItemIdentity.keyOf("bread", null));
    }

    @Test
    void nexoItemUsesNexoKeyAndNotItsBaseMaterial() {
        ItemKey key = ItemIdentity.keyOf("bread", "rye_bread");
        assertEquals(new ItemKey(ItemKey.Namespace.NEXO, "rye_bread"), key);
        assertNotEquals(new ItemKey(ItemKey.Namespace.MINECRAFT, "bread"), key);
    }

    @Test
    void blankNexoIdCountsAsNotNexo() {
        assertEquals(new ItemKey(ItemKey.Namespace.MINECRAFT, "bread"), ItemIdentity.keyOf("bread", ""));
    }
}
