package ru.outlands.food.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.outlands.food.config.model.ItemKey;
import ru.outlands.food.config.model.LogLevel;
import ru.outlands.food.config.model.Profile;

/** The configs shipped in the jar (spec section 11) must load cleanly. */
class DefaultConfigsTest {

    @TempDir
    Path dir;

    @BeforeEach
    void installDefaults() throws IOException {
        for (String resource : ConfigLoader.DEFAULT_RESOURCES) {
            try (InputStream in = getClass().getResourceAsStream("/" + resource)) {
                assertNotNull(in, "missing default resource " + resource);
                Path target = dir.resolve(resource);
                Files.createDirectories(target.getParent());
                Files.copy(in, target);
            }
        }
    }

    private ConfigLoadResult load(ItemKeyChecker checker) {
        return new ConfigLoader(checker).load(dir);
    }

    @Test
    void defaultsLoadWithoutAnyIssue() {
        ConfigLoadResult r = load(ItemKeyChecker.formatOnly());
        assertEquals(List.of(), r.issues());
    }

    /**
     * Material cannot be initialised without a server, but its constant names can be read by reflection without
     * initialising the class. Checks every vanilla id of the shipped profiles against the real 1.21.11 API.
     */
    @Test
    void everyVanillaItemInTheDefaultsIsARealMaterial() throws Exception {
        Class<?> material = Class.forName("org.bukkit.Material", false, getClass().getClassLoader());
        Set<String> names = java.util.Arrays.stream(material.getDeclaredFields())
                .filter(java.lang.reflect.Field::isEnumConstant)
                .map(java.lang.reflect.Field::getName)
                .collect(java.util.stream.Collectors.toSet());
        assertTrue(names.contains("BREAD"), "reflection found no Material constants");

        ItemKeyChecker byName = key -> key.namespace() == ItemKey.Namespace.MINECRAFT
                ? (names.contains(key.id().toUpperCase(java.util.Locale.ROOT))
                        ? ItemExistence.EXISTS : ItemExistence.MISSING)
                : ItemExistence.UNKNOWN;
        ConfigLoadResult r = load(byName);
        assertEquals(List.of(), r.issues());
        assertEquals(32, r.config().profiles().size());
    }

    @Test
    void bukkitCheckerLeavesNexoKeysUndecided() {
        // The vanilla branch needs a running server (Material); only the Nexo branch is testable here.
        assertEquals(ItemExistence.UNKNOWN, new BukkitItemKeyChecker().check(ItemKey.parse("nexo:rotten_scraps")));
    }

    @Test
    void defaultSettingsMatchTheSpec() {
        var s = load(ItemKeyChecker.formatOnly()).config().settings();
        assertEquals(java.time.Duration.ofMinutes(30), s.batch());
        assertEquals(java.time.Duration.ofSeconds(60), s.scanInterval());
        assertEquals(1.0, s.timeScale());
        assertEquals(LogLevel.INFO, s.logLevel());
    }

    @Test
    void defaultPresetMatchesSection11_5() {
        var stages = load(ItemKeyChecker.formatOnly()).config().presets().get("default").stages();
        assertEquals(List.of("fresh", "stale", "old", "spoiled"), stages.stream().map(s -> s.id()).toList());
        assertEquals(List.of(83, 750, 917, 1000), stages.stream().map(s -> s.untilPermille()).toList());
        assertEquals(List.of(1.0, 1.0, 0.5, 0.1), stages.stream().map(s -> s.foodMultiplier()).toList());
        assertEquals(List.of(1.0, 1.0, 0.5, 0.1), stages.stream().map(s -> s.saturationMultiplier()).toList());
        var hunger = stages.get(3).effects().get(0);
        assertEquals("hunger", hunger.type());
        assertEquals(1, hunger.level());
        assertEquals(java.time.Duration.ofMinutes(3), hunger.duration());
        assertTrue(stages.subList(0, 3).stream().allMatch(s -> s.effects().isEmpty()));
    }

    @Test
    void defaultRotGroupsMatchSection11_6() {
        var groups = load(ItemKeyChecker.formatOnly()).config().rotGroups();
        assertEquals(Set.of("rotten_bowl", "rotten_produce", "rotten_scraps"), groups.keySet());
        assertEquals(ItemKey.parse("minecraft:bowl"), groups.get("rotten_bowl").emptyInto().orElseThrow());
        assertTrue(groups.get("rotten_produce").emptyInto().isEmpty());
        assertEquals(0.65, groups.get("rotten_scraps").compostChance());
    }

    @Test
    void defaultProfilesMatchSection11_7() {
        var config = load(ItemKeyChecker.formatOnly()).config();
        assertEquals(10 + 6 + 8 + 4 + 4, config.profiles().size());
        Profile bread = config.profileFor(ItemKey.parse("minecraft:bread")).orElseThrow();
        assertEquals(java.time.Duration.ofHours(24), bread.lifetime());
        assertEquals("rotten_scraps", bread.rot().id());
        assertEquals("rotten_bowl", config.profileFor(ItemKey.parse("minecraft:rabbit_stew")).orElseThrow().rot().id());
        assertEquals("rotten_produce", config.profileFor(ItemKey.parse("minecraft:apple")).orElseThrow().rot().id());
    }

    @Test
    void excludedFoodsHaveNoProfile() {
        var config = load(ItemKeyChecker.formatOnly()).config();
        for (String id : List.of("golden_apple", "enchanted_golden_apple", "golden_carrot", "chorus_fruit",
                "dried_kelp", "honey_bottle", "rotten_flesh", "spider_eye", "poisonous_potato", "milk_bucket")) {
            assertTrue(config.profileFor(ItemKey.parse("minecraft:" + id)).isEmpty(), id);
        }
    }
}
