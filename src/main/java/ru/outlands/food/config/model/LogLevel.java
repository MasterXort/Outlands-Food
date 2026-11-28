package ru.outlands.food.config.model;

import java.util.Locale;
import ru.outlands.food.config.ConfigException;

/** Plugin log verbosity ({@code debug.log_level}). */
public enum LogLevel {
    /** Normal output. */
    INFO,
    /** Also log tags, settle, stage changes and rot conversions. */
    DEBUG;

    /**
     * Parses {@code info} or {@code debug}.
     *
     * @param text value from the config
     * @return the level
     * @throws ConfigException on any other value
     */
    public static LogLevel parse(String text) {
        String normalized = text == null ? "" : text.strip().toLowerCase(Locale.ROOT);
        return switch (normalized) {
            case "info" -> INFO;
            case "debug" -> DEBUG;
            default -> throw new ConfigException("log_level '" + text + "' is invalid (expected info or debug)");
        };
    }
}
