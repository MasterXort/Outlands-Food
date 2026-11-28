package ru.outlands.food.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class DurationParserTest {

    @Test
    void parsesSingleUnits() {
        assertEquals(Duration.ofMinutes(30), DurationParser.parse("30m"));
        assertEquals(Duration.ofHours(12), DurationParser.parse("12h"));
        assertEquals(Duration.ofDays(2), DurationParser.parse("2d"));
        assertEquals(Duration.ofSeconds(60), DurationParser.parse("60s"));
    }

    @Test
    void parsesCombinedUnits() {
        assertEquals(Duration.ofMinutes(90), DurationParser.parse("1h30m"));
        assertEquals(Duration.ofSeconds(86400 + 3600 + 60 + 1), DurationParser.parse("1d1h1m1s"));
    }

    @Test
    void trimsSurroundingWhitespaceAndAcceptsUpperCase() {
        assertEquals(Duration.ofHours(24), DurationParser.parse("  24H "));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "  ", "30", "m", "1.5h", "-5m", "1h 30m", "1x", "5m5m", "0s", "0m0s", "abc",
            "99999999999999999999d"})
    void rejectsInvalidInput(String text) {
        assertThrows(ConfigException.class, () -> DurationParser.parse(text));
    }

    @Test
    void rejectsNull() {
        assertThrows(ConfigException.class, () -> DurationParser.parse(null));
    }

    @Test
    void rejectsOverflow() {
        assertThrows(ConfigException.class, () -> DurationParser.parse("9223372036854775807d"));
    }

    @Test
    void errorMessageNamesTheOffendingText() {
        ConfigException e = assertThrows(ConfigException.class, () -> DurationParser.parse("30"));
        org.junit.jupiter.api.Assertions.assertTrue(e.getMessage().contains("30"), e.getMessage());
    }
}
