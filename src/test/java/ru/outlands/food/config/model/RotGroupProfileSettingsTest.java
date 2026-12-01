package ru.outlands.food.config.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import ru.outlands.food.config.ConfigException;

class RotGroupProfileSettingsTest {

    private static final ItemKey SCRAPS = ItemKey.parse("nexo:rotten_scraps");
    private static final ItemKey BREAD = ItemKey.parse("minecraft:bread");
    private static final StagePreset PRESET =
            new StagePreset("default", List.of(new Stage("a", 1000, "x", 1.0, 1.0, List.of())));

    private static RotGroup group() {
        return new RotGroup("rotten_scraps", SCRAPS, Optional.empty(), true, 0.65);
    }

    @Test
    void compostableGroupNeedsChanceInRange() {
        assertEquals(0.65, group().compostChance());
        assertThrows(ConfigException.class, () -> new RotGroup("g", SCRAPS, Optional.empty(), true, 1.1));
        assertThrows(ConfigException.class, () -> new RotGroup("g", SCRAPS, Optional.empty(), true, -0.1));
        assertThrows(ConfigException.class, () -> new RotGroup("g", SCRAPS, Optional.empty(), true, Double.NaN));
    }

    @Test
    void nonCompostableGroupIgnoresChance() {
        RotGroup g = new RotGroup("g", SCRAPS, Optional.of(ItemKey.parse("minecraft:bowl")), false, 0.0);
        assertFalse(g.compostable());
        assertEquals(Optional.of(ItemKey.parse("minecraft:bowl")), g.emptyInto());
    }

    @Test
    void groupIdMustBeAValidIdentifier() {
        assertThrows(ConfigException.class, () -> new RotGroup("Bad Id", SCRAPS, Optional.empty(), false, 0.0));
    }

    @Test
    void profileKeepsResolvedReferences() {
        Profile p = new Profile("bread", List.of(BREAD), Duration.ofHours(24), PRESET, group(),
                Duration.ofMinutes(30));
        assertEquals("bread", p.id());
        assertEquals(PRESET, p.stages());
        assertEquals(Duration.ofMinutes(30), p.batch());
        assertTrue(p.items().contains(BREAD));
    }

    @Test
    void profileRejectsEmptyOrDuplicateItems() {
        assertThrows(ConfigException.class,
                () -> new Profile("p", List.of(), Duration.ofHours(1), PRESET, group(), Duration.ofMinutes(30)));
        assertThrows(ConfigException.class,
                () -> new Profile("p", List.of(BREAD, BREAD), Duration.ofHours(1), PRESET, group(),
                        Duration.ofMinutes(30)));
    }

    @Test
    void profileRejectsNonPositiveDurationsAndBadId() {
        assertThrows(ConfigException.class,
                () -> new Profile("p", List.of(BREAD), Duration.ZERO, PRESET, group(), Duration.ofMinutes(30)));
        assertThrows(ConfigException.class,
                () -> new Profile("p", List.of(BREAD), Duration.ofHours(1), PRESET, group(), Duration.ZERO));
        assertThrows(ConfigException.class,
                () -> new Profile("Bad Id", List.of(BREAD), Duration.ofHours(1), PRESET, group(),
                        Duration.ofMinutes(30)));
    }

    @Test
    void settingsDefaultsAreTheDocumentedOnes() {
        Settings d = Settings.defaults();
        assertEquals(Duration.ofMinutes(30), d.batch());
        assertEquals(Duration.ofSeconds(60), d.scanInterval());
        assertEquals(1.0, d.timeScale());
        assertEquals(LogLevel.INFO, d.logLevel());
    }

    @Test
    void settingsValidateRanges() {
        Duration thirty = Duration.ofMinutes(30);
        Duration minute = Duration.ofSeconds(60);
        assertThrows(ConfigException.class, () -> new Settings(thirty, minute, 0.0, LogLevel.INFO));
        assertThrows(ConfigException.class, () -> new Settings(thirty, minute, -1.0, LogLevel.INFO));
        assertThrows(ConfigException.class,
                () -> new Settings(thirty, minute, Double.POSITIVE_INFINITY, LogLevel.INFO));
        assertThrows(ConfigException.class, () -> new Settings(Duration.ZERO, minute, 1.0, LogLevel.INFO));
        assertThrows(ConfigException.class, () -> new Settings(thirty, Duration.ZERO, 1.0, LogLevel.INFO));
    }

    @Test
    void logLevelParsesKnownNamesOnly() {
        assertEquals(LogLevel.DEBUG, LogLevel.parse("debug"));
        assertEquals(LogLevel.INFO, LogLevel.parse(" INFO "));
        assertThrows(ConfigException.class, () -> LogLevel.parse("trace"));
    }
}
