package ru.outlands.food.config;

import java.time.Duration;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Parses durations such as {@code 30m}, {@code 12h}, {@code 2d}, {@code 1h30m}, {@code 60s}. */
public final class DurationParser {

    private static final Pattern WHOLE = Pattern.compile("(?:[0-9]+[dhms])+");
    private static final Pattern PART = Pattern.compile("([0-9]+)([dhms])");

    private DurationParser() {
    }

    /**
     * Parses a duration.
     *
     * <p>Units are {@code d}, {@code h}, {@code m}, {@code s}; each may appear once, in any order. A bare number
     * (no unit), a sign, a fraction and spaces inside the text are rejected. The result is always positive.
     *
     * @param text text from the config, surrounding whitespace and letter case are ignored
     * @return a positive duration
     * @throws ConfigException if the text is not a valid duration
     */
    public static Duration parse(String text) {
        if (text == null || text.isBlank()) {
            throw new ConfigException("duration is empty (expected e.g. 30m, 12h, 2d, 1h30m, 60s)");
        }
        String normalized = text.strip().toLowerCase(Locale.ROOT);
        if (!WHOLE.matcher(normalized).matches()) {
            throw new ConfigException("invalid duration '" + text.strip()
                    + "' (expected e.g. 30m, 12h, 2d, 1h30m, 60s; a unit d/h/m/s is required)");
        }
        Set<String> seen = new HashSet<>();
        long seconds = 0;
        Matcher m = PART.matcher(normalized);
        try {
            while (m.find()) {
                String unit = m.group(2);
                if (!seen.add(unit)) {
                    throw new ConfigException("invalid duration '" + text.strip() + "': unit '" + unit
                            + "' is used twice");
                }
                long amount = Long.parseLong(m.group(1));
                seconds = Math.addExact(seconds, Math.multiplyExact(amount, secondsPer(unit)));
            }
            Duration result = Duration.ofSeconds(seconds);
            result.toMillis(); // fails on values that do not fit into milliseconds
            if (result.isZero()) {
                throw new ConfigException("duration '" + text.strip() + "' must be greater than zero");
            }
            return result;
        } catch (ArithmeticException | NumberFormatException e) {
            throw new ConfigException("duration '" + text.strip() + "' is too large");
        }
    }

    private static long secondsPer(String unit) {
        return switch (unit) {
            case "d" -> 86_400L;
            case "h" -> 3_600L;
            case "m" -> 60L;
            default -> 1L;
        };
    }
}
