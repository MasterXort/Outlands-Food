package ru.outlands.food.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PercentParserTest {

    @Test
    void parsesWithAndWithoutPercentSign() {
        assertEquals(83, PercentParser.parse("8.3%").permille());
        assertEquals(83, PercentParser.parse("8.3").permille());
        assertEquals(750, PercentParser.parse("75%").permille());
        assertEquals(917, PercentParser.parse("91.7%").permille());
        assertEquals(1000, PercentParser.parse("100").permille());
        assertEquals(0, PercentParser.parse("0%").permille());
    }

    @Test
    void exactValuesAreNotMarkedAsRounded() {
        assertFalse(PercentParser.parse("8.3%").rounded());
        assertFalse(PercentParser.parse("8.30%").rounded());
        assertFalse(PercentParser.parse("75").rounded());
    }

    @Test
    void roundsToTenthsAndFlagsIt() {
        PercentParser.Percent p = PercentParser.parse("8.34%");
        assertEquals(83, p.permille());
        assertTrue(p.rounded());
        assertEquals(84, PercentParser.parse("8.35%").permille());
        assertEquals(84, PercentParser.parse("8.36").permille());
        assertEquals(917, PercentParser.parse("91.666%").permille());
        assertTrue(PercentParser.parse("91.666%").rounded());
    }

    @Test
    void roundingCanReachTheUpperBound() {
        assertEquals(1000, PercentParser.parse("99.96%").permille());
    }

    @Test
    void acceptsSpaceBeforeSignAndSurroundingWhitespace() {
        assertEquals(83, PercentParser.parse(" 8.3 % ").permille());
    }

    @Test
    void formatsPermilleBackToText() {
        assertEquals("8.3%", PercentParser.format(83));
        assertEquals("75.0%", PercentParser.format(750));
        assertEquals("100.0%", PercentParser.format(1000));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "%", "abc", "8,3%", "-1%", "100.1%", "101", "8.3%%", "1e2", "NaN", "8.3 percent"})
    void rejectsInvalidInput(String text) {
        assertThrows(ConfigException.class, () -> PercentParser.parse(text));
    }

    @Test
    void rejectsNull() {
        assertThrows(ConfigException.class, () -> PercentParser.parse(null));
    }
}
