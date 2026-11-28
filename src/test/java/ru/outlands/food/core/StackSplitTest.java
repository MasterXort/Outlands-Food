package ru.outlands.food.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class StackSplitTest {

    @Test
    void totalWithinMaxIsOnePart() {
        assertEquals(List.of(16), StackSplit.split(16, 64));
        assertEquals(List.of(64), StackSplit.split(64, 64));
        assertEquals(List.of(1), StackSplit.split(1, 1));
    }

    @Test
    void totalAboveMaxSplitsIntoFullStacksAndRemainder() {
        assertEquals(List.of(16, 16, 8), StackSplit.split(40, 16));
        assertEquals(List.of(16, 16), StackSplit.split(32, 16));
    }

    @Test
    void firstPartIsTheMainStackAndNeverEmpty() {
        List<Integer> parts = StackSplit.split(65, 64);
        assertEquals(List.of(64, 1), parts);
    }

    @Test
    void maxOfOneGivesSingleItems() {
        assertEquals(List.of(1, 1, 1), StackSplit.split(3, 1));
    }

    @Test
    void partsAlwaysSumToTotal() {
        for (int total = 1; total <= 200; total++) {
            for (int max = 1; max <= 70; max += 3) {
                List<Integer> parts = StackSplit.split(total, max);
                assertEquals(total, parts.stream().mapToInt(Integer::intValue).sum());
                for (int part : parts) {
                    assertTrue(part >= 1 && part <= max);
                }
            }
        }
    }

    @Test
    void nothingToSplitGivesNoParts() {
        assertEquals(List.of(), StackSplit.split(0, 64));
        assertEquals(List.of(), StackSplit.split(-5, 64));
    }

    @Test
    void maxBelowOneIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> StackSplit.split(5, 0));
        assertThrows(IllegalArgumentException.class, () -> StackSplit.split(5, -1));
    }
}
