package ru.outlands.food.task;

import java.time.Duration;
import java.util.UUID;

/**
 * Spreads the periodic inventory scan over the interval: every player gets a fixed tick inside it, so the players are
 * not all processed in the same tick (spec 5.1).
 */
public final class ScanSchedule {

    private static final long MILLIS_PER_TICK = 50;

    private final int intervalTicks;

    /**
     * Creates a schedule.
     *
     * @param intervalTicks scan interval in ticks, at least 1
     * @throws IllegalArgumentException if the interval is below 1
     */
    public ScanSchedule(int intervalTicks) {
        if (intervalTicks < 1) {
            throw new IllegalArgumentException("scan interval must be at least 1 tick, got " + intervalTicks);
        }
        this.intervalTicks = intervalTicks;
    }

    /** Schedule for a configured interval: rounded up to whole ticks, at least 1, capped at {@code int} range. */
    public static ScanSchedule of(Duration interval) {
        long ticks = Math.max(1, (interval.toMillis() + MILLIS_PER_TICK - 1) / MILLIS_PER_TICK);
        return new ScanSchedule((int) Math.min(ticks, Integer.MAX_VALUE));
    }

    /** Interval in ticks. */
    public int intervalTicks() {
        return intervalTicks;
    }

    /** The tick (modulo the interval) on which this player is scanned. */
    public int slotOf(UUID player) {
        long h = (player.getMostSignificantBits() ^ player.getLeastSignificantBits()) * 0x9E3779B97F4A7C15L;
        h ^= h >>> 32;
        return (int) Math.floorMod(h, (long) intervalTicks);
    }

    /** Whether the player is scanned on this server tick. */
    public boolean isDue(UUID player, long tick) {
        return Math.floorMod(tick, (long) intervalTicks) == slotOf(player);
    }
}
