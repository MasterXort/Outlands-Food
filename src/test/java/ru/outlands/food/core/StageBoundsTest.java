package ru.outlands.food.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import org.junit.jupiter.api.Test;
import ru.outlands.food.config.model.Stage;
import ru.outlands.food.config.model.StagePreset;

class StageBoundsTest {

    @Test
    void startsAreThePreviousEndsAndTheFirstStartsAtZero() {
        StageBounds bounds = StageBounds.of(83, 750, 917, 1000);

        assertEquals(4, bounds.count());
        assertEquals(0, bounds.start(0));
        assertEquals(83, bounds.end(0));
        assertEquals(83, bounds.start(1));
        assertEquals(750, bounds.end(1));
        assertEquals(917, bounds.start(3));
        assertEquals(1000, bounds.end(3));
    }

    @Test
    void aSingleStageCoversEverything() {
        StageBounds bounds = StageBounds.of(1000);

        assertEquals(1, bounds.count());
        assertEquals(0, bounds.start(0));
        assertEquals(1000, bounds.end(0));
    }

    @Test
    void rejectsEmptyThresholds() {
        assertThrows(IllegalArgumentException.class, StageBounds::of);
    }

    @Test
    void rejectsThresholdsThatDoNotIncreaseStrictly() {
        assertThrows(IllegalArgumentException.class, () -> StageBounds.of(500, 500, 1000));
        assertThrows(IllegalArgumentException.class, () -> StageBounds.of(600, 500, 1000));
    }

    @Test
    void rejectsThresholdsThatDoNotEndAt1000() {
        assertThrows(IllegalArgumentException.class, () -> StageBounds.of(500, 900));
        assertThrows(IllegalArgumentException.class, () -> StageBounds.of(500, 1001));
    }

    @Test
    void rejectsNonPositiveFirstThreshold() {
        assertThrows(IllegalArgumentException.class, () -> StageBounds.of(0, 1000));
    }

    @Test
    void rejectsAStageIndexOutOfRange() {
        StageBounds bounds = StageBounds.of(500, 1000);

        assertThrows(IndexOutOfBoundsException.class, () -> bounds.start(2));
        assertThrows(IndexOutOfBoundsException.class, () -> bounds.end(-1));
    }

    @Test
    void readsThresholdsFromAConfigPreset() {
        StagePreset preset = new StagePreset("p", List.of(
                new Stage("a", 83, "<green>a", 1.0, 1.0, List.of()),
                new Stage("b", 1000, "<red>b", 0.5, 0.5, List.of())));

        StageBounds bounds = StageBounds.of(preset);

        assertEquals(2, bounds.count());
        assertEquals(83, bounds.end(0));
        assertEquals(83, bounds.start(1));
    }
}
