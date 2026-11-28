package ru.outlands.food.core;

import java.util.ArrayList;
import java.util.List;

/** Splits an amount into stacks of at most a maximum size (spec 8: rot stacks are limited by the rot item's stack size). */
public final class StackSplit {

    private StackSplit() {
    }

    /**
     * Splits {@code total} items into stacks.
     *
     * @param total how many items; {@code <= 0} gives no stacks
     * @param max   maximum stack size, at least 1
     * @return stack sizes: full stacks first, the remainder last; they always sum to {@code total}
     * @throws IllegalArgumentException if {@code max < 1}
     */
    public static List<Integer> split(int total, int max) {
        if (max < 1) {
            throw new IllegalArgumentException("max stack size must be at least 1: " + max);
        }
        List<Integer> parts = new ArrayList<>();
        for (int left = total; left > 0; left -= max) {
            parts.add(Math.min(left, max));
        }
        return parts;
    }
}
