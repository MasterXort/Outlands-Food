package ru.outlands.food.config;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.regex.Pattern;

/** Parses percentages such as {@code 8.3%} or {@code 8.3} into integer permille (0.1% precision). */
public final class PercentParser {

    private static final Pattern FORMAT = Pattern.compile("[0-9]+(?:[.][0-9]+)?[ ]*%?");
    private static final BigDecimal TEN = BigDecimal.TEN;

    private PercentParser() {
    }

    /**
     * A parsed percentage.
     *
     * @param permille value in permille, 0..1000 (8.3% is 83)
     * @param rounded  true if the text had more than one decimal digit and was rounded to tenths of a percent
     */
    public record Percent(int permille, boolean rounded) {
    }

    /**
     * Parses a percentage in the range 0..100.
     *
     * <p>More than one decimal digit is rounded half-up to tenths and reported through {@link Percent#rounded()}
     * so the caller can warn the admin.
     *
     * @param text text from the config, with or without {@code %}
     * @return permille value
     * @throws ConfigException if the text is not a number or is outside 0..100
     */
    public static Percent parse(String text) {
        if (text == null || text.isBlank()) {
            throw new ConfigException("percent is empty (expected e.g. 8.3% or 75)");
        }
        String trimmed = text.strip();
        if (!FORMAT.matcher(trimmed).matches()) {
            throw new ConfigException("invalid percent '" + trimmed + "' (expected e.g. 8.3% or 75)");
        }
        BigDecimal value = new BigDecimal(trimmed.replace("%", "").strip());
        BigDecimal tenths = value.multiply(TEN).setScale(0, RoundingMode.HALF_UP);
        boolean rounded = value.multiply(TEN).compareTo(tenths) != 0;
        if (tenths.compareTo(BigDecimal.valueOf(1000)) > 0) {
            throw new ConfigException("percent '" + trimmed + "' is out of range 0..100");
        }
        return new Percent(tenths.intValueExact(), rounded);
    }

    /**
     * Formats permille back to text for messages.
     *
     * @param permille value in permille
     * @return text such as {@code 8.3%}
     */
    public static String format(int permille) {
        return (permille / 10) + "." + (permille % 10) + "%";
    }
}
