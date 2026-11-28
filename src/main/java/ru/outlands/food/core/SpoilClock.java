package ru.outlands.food.core;

import java.util.function.LongSupplier;

/**
 * The single point where {@code debug.time_scale} is applied: every "now" used for spoilage comes from here.
 */
public final class SpoilClock {

    private final double timeScale;
    private final LongSupplier realMillis;

    /**
     * Creates a clock.
     *
     * @param timeScale  speed-up factor, 1.0 on production; must be finite and positive
     * @param realMillis source of real epoch milliseconds
     * @throws IllegalArgumentException if the scale is not finite and positive
     */
    public SpoilClock(double timeScale, LongSupplier realMillis) {
        requireScale(timeScale);
        this.timeScale = timeScale;
        this.realMillis = realMillis;
    }

    /** A clock over {@link System#currentTimeMillis()}. */
    public static SpoilClock system(double timeScale) {
        return new SpoilClock(timeScale, System::currentTimeMillis);
    }

    /** Scales a real timestamp by a time scale (the identity for 1.0). */
    public static long scale(long realMillis, double timeScale) {
        requireScale(timeScale);
        if (timeScale == 1.0) {
            return realMillis;
        }
        return (long) Math.floor(realMillis * timeScale);
    }

    /** Current spoilage time in epoch milliseconds, with the time scale applied. */
    public long now() {
        return scale(realMillis.getAsLong(), timeScale);
    }

    private static void requireScale(double timeScale) {
        if (!(timeScale > 0) || Double.isInfinite(timeScale)) {
            throw new IllegalArgumentException("time scale must be finite and positive, got " + timeScale);
        }
    }
}
