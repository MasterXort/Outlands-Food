package ru.outlands.food.core;

import java.math.BigInteger;

/** Overflow-safe helpers for {@link SpoilMath}. Timestamps and ages are epoch milliseconds in {@code long}. */
final class Exact {

    private static final BigInteger LONG_MAX = BigInteger.valueOf(Long.MAX_VALUE);

    private Exact() {
    }

    /** {@code a - b}, saturating at the {@code long} bounds instead of wrapping around. */
    static long saturatingSub(long a, long b) {
        long result = a - b;
        if (((a ^ b) & (a ^ result)) < 0) {
            return a >= 0 ? Long.MAX_VALUE : Long.MIN_VALUE;
        }
        return result;
    }

    /** A non-negative big value as a {@code long}, saturating at {@link Long#MAX_VALUE}. */
    static long toLongSaturated(BigInteger value) {
        return value.compareTo(LONG_MAX) > 0 ? Long.MAX_VALUE : value.longValue();
    }

    /** {@code floor(age * 1000 / lifetime)} for a non-negative age and a positive lifetime, saturating at int max. */
    static int permille(long age, long lifetime) {
        long value;
        if (age <= Long.MAX_VALUE / 1000) {
            value = age * 1000 / lifetime;
        } else {
            value = toLongSaturated(BigInteger.valueOf(age).multiply(BigInteger.valueOf(1000))
                    .divide(BigInteger.valueOf(lifetime)));
        }
        return value > Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) value;
    }

    /** Rejects NaN and infinite rates. */
    static void requireFinite(double rate) {
        if (Double.isNaN(rate) || Double.isInfinite(rate)) {
            throw new IllegalArgumentException("rate must be finite, got " + rate);
        }
    }

    /** Rejects rates that are not finite and strictly positive. */
    static void requirePositive(double rate) {
        if (!(rate > 0) || Double.isInfinite(rate)) {
            throw new IllegalArgumentException("rate must be finite and positive, got " + rate);
        }
    }
}
