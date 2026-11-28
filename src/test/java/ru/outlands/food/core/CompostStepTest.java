package ru.outlands.food.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CompostStepTest {

    @Test
    void rollBelowChanceRaisesTheLevelAndConsumesTheItem() {
        CompostStep step = CompostStep.apply(0, 0.65, 0.649);
        assertTrue(step.consumed());
        assertTrue(step.raised());
        assertEquals(1, step.newLevel());
    }

    @Test
    void rollAtOrAboveChanceKeepsTheLevelButStillConsumesTheItem() {
        CompostStep atChance = CompostStep.apply(3, 0.65, 0.65);
        assertTrue(atChance.consumed());
        assertFalse(atChance.raised());
        assertEquals(3, atChance.newLevel());
        assertFalse(CompostStep.apply(3, 0.65, 0.99).raised());
    }

    @Test
    void chanceOneAlwaysRaisesAndChanceZeroNeverDoes() {
        assertTrue(CompostStep.apply(2, 1.0, 0.999999).raised());
        assertFalse(CompostStep.apply(2, 0.0, 0.0).raised());
    }

    @Test
    void levelSixCanReachSeven() {
        assertEquals(7, CompostStep.apply(6, 1.0, 0.0).newLevel());
    }

    @Test
    void fullComposterTakesNothing() {
        for (int level : new int[] {7, 8}) {
            CompostStep step = CompostStep.apply(level, 1.0, 0.0);
            assertFalse(step.consumed());
            assertFalse(step.raised());
            assertEquals(level, step.newLevel());
        }
    }

    @Test
    void levelOutsideTheComposterRangeIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> CompostStep.apply(-1, 0.5, 0.1));
        assertThrows(IllegalArgumentException.class, () -> CompostStep.apply(9, 0.5, 0.1));
    }

    @Test
    void chanceAndRollOutsideZeroToOneAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> CompostStep.apply(0, 1.1, 0.1));
        assertThrows(IllegalArgumentException.class, () -> CompostStep.apply(0, -0.1, 0.1));
        assertThrows(IllegalArgumentException.class, () -> CompostStep.apply(0, 0.5, 1.0));
        assertThrows(IllegalArgumentException.class, () -> CompostStep.apply(0, 0.5, -0.1));
    }
}
