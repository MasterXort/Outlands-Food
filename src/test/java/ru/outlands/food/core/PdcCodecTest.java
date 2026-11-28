package ru.outlands.food.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class PdcCodecTest {

    private static final SpoilData DATA = new SpoilData("bread", 1_700_000_000_000L, 1.0, "fresh");

    @Test
    void emptyContainerHasNoMark() {
        assertInstanceOf(TagState.Absent.class, PdcCodec.read(new MapTags()));
    }

    @Test
    void writeThenReadGivesTheSameData() {
        MapTags tags = new MapTags();
        PdcCodec.write(tags, DATA);
        TagState state = PdcCodec.read(tags);
        assertEquals(new TagState.Present(DATA), state);
    }

    @Test
    void writesFormatVersionOne() {
        MapTags tags = new MapTags();
        PdcCodec.write(tags, DATA);
        assertEquals(1, tags.values.get("data_version"));
        assertEquals("bread", tags.values.get("profile"));
        assertEquals(1_700_000_000_000L, tags.values.get("anchor"));
        assertEquals(1.0, tags.values.get("rate"));
        assertEquals("fresh", tags.values.get("shown_stage"));
    }

    @Test
    void missingShownStageRemovesTheOldKey() {
        MapTags tags = new MapTags();
        PdcCodec.write(tags, DATA);
        PdcCodec.write(tags, DATA.withShownStage(null));
        assertFalse(tags.values.containsKey("shown_stage"));
        assertEquals(new TagState.Present(DATA.withShownStage(null)), PdcCodec.read(tags));
    }

    @Test
    void reservedFrozenAgeIsNeverWritten() {
        MapTags tags = new MapTags();
        PdcCodec.write(tags, DATA);
        assertFalse(tags.values.containsKey("frozen_age"));
    }

    @Test
    void reservedFrozenAgeIsLeftAloneWhenPresent() {
        MapTags tags = new MapTags();
        tags.setLong("frozen_age", 42L);
        PdcCodec.write(tags, DATA);
        assertEquals(42L, tags.values.get("frozen_age"));
    }

    @Test
    void newerFormatIsUnsupportedAndMustNotBeOverwritten() {
        MapTags tags = new MapTags();
        PdcCodec.write(tags, DATA);
        tags.setInt("data_version", 2);
        assertEquals(new TagState.Unsupported(2), PdcCodec.read(tags));
    }

    @Test
    void markWithoutVersionIsNotOurs() {
        MapTags tags = new MapTags();
        tags.setString("profile", "bread");
        tags.setLong("anchor", 5L);
        assertInstanceOf(TagState.Absent.class, PdcCodec.read(tags));
    }

    @Test
    void versionWithoutAnchorIsCorrupt() {
        MapTags tags = new MapTags();
        PdcCodec.write(tags, DATA);
        tags.remove("anchor");
        assertInstanceOf(TagState.Corrupt.class, PdcCodec.read(tags));
    }

    @Test
    void versionWithoutProfileIsCorrupt() {
        MapTags tags = new MapTags();
        PdcCodec.write(tags, DATA);
        tags.remove("profile");
        assertInstanceOf(TagState.Corrupt.class, PdcCodec.read(tags));
    }

    @Test
    void wrongValueTypeIsCorruptNotAnException() {
        MapTags tags = new MapTags();
        PdcCodec.write(tags, DATA);
        tags.setString("anchor", "yesterday");
        assertInstanceOf(TagState.Corrupt.class, PdcCodec.read(tags));
    }

    @Test
    void nanRateIsCorrupt() {
        MapTags tags = new MapTags();
        PdcCodec.write(tags, DATA);
        tags.setDouble("rate", Double.NaN);
        assertInstanceOf(TagState.Corrupt.class, PdcCodec.read(tags));
    }

    @Test
    void zeroRateIsValidForFutureFreezing() {
        MapTags tags = new MapTags();
        PdcCodec.write(tags, DATA.withRate(0.0));
        assertEquals(new TagState.Present(DATA.withRate(0.0)), PdcCodec.read(tags));
    }

    @Test
    void dataRejectsBlankProfileAndNonFiniteRate() {
        assertThrows(IllegalArgumentException.class, () -> new SpoilData(" ", 0L, 1.0, null));
        assertThrows(IllegalArgumentException.class, () -> new SpoilData("bread", 0L, Double.NaN, null));
        assertThrows(IllegalArgumentException.class,
                () -> new SpoilData("bread", 0L, Double.POSITIVE_INFINITY, null));
    }
}
