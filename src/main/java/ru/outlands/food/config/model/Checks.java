package ru.outlands.food.config.model;

import java.util.regex.Pattern;
import ru.outlands.food.config.ConfigException;

/** Shared field checks for the config models. */
final class Checks {

    private static final Pattern ID = Pattern.compile("[a-z0-9_]+");

    private Checks() {
    }

    /** Checks an id of a profile, preset, stage or rot group: lower-case letters, digits and underscore. */
    static String id(String value, String what) {
        if (value == null || !ID.matcher(value).matches()) {
            throw new ConfigException(what + " id '" + value + "' is invalid (allowed: a-z, 0-9, _)");
        }
        return value;
    }

    /** Checks a finite, non-negative number. */
    static double nonNegative(double value, String what) {
        if (!Double.isFinite(value) || value < 0) {
            throw new ConfigException(what + " must be a number >= 0, got " + value);
        }
        return value;
    }

    /** Checks a probability in 0..1. */
    static double probability(double value, String what) {
        if (!Double.isFinite(value) || value < 0 || value > 1) {
            throw new ConfigException(what + " must be between 0.0 and 1.0, got " + value);
        }
        return value;
    }

    /** Checks a strictly positive duration. */
    static java.time.Duration positive(java.time.Duration value, String what) {
        if (value == null || value.isZero() || value.isNegative()) {
            throw new ConfigException(what + " must be greater than zero");
        }
        return value;
    }
}
