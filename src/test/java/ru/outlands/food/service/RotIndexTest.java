package ru.outlands.food.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import ru.outlands.food.config.FoodConfig;
import ru.outlands.food.config.model.ItemKey;
import ru.outlands.food.config.model.RotGroup;
import ru.outlands.food.config.model.Settings;

class RotIndexTest {

    private static RotGroup group(String id, String item) {
        return new RotGroup(id, ItemKey.parse(item), Optional.empty(), false, 0.0);
    }

    private static RotIndex index(RotGroup... groups) {
        Map<String, RotGroup> byId = new LinkedHashMap<>();
        for (RotGroup g : groups) {
            byId.put(g.id(), g);
        }
        return RotIndex.of(new FoodConfig(Settings.defaults(), Map.of(), byId, Map.of(), Map.of()));
    }

    @Test
    void findsTheGroupByItsRotItem() {
        RotIndex index = index(group("a", "nexo:rotten_a"), group("b", "minecraft:rotten_flesh"));
        assertEquals("a", index.groupOf(ItemKey.parse("nexo:rotten_a")).orElseThrow().id());
        assertEquals("b", index.groupOf(ItemKey.parse("minecraft:rotten_flesh")).orElseThrow().id());
    }

    @Test
    void unknownItemHasNoGroup() {
        assertTrue(index(group("a", "nexo:rotten_a")).groupOf(ItemKey.parse("minecraft:bread")).isEmpty());
    }

    @Test
    void whenTwoGroupsShareAnItemTheFirstInConfigOrderWins() {
        RotIndex index = index(group("first", "nexo:shared"), group("second", "nexo:shared"));
        assertEquals("first", index.groupOf(ItemKey.parse("nexo:shared")).orElseThrow().id());
    }
}
