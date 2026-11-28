package ru.outlands.food.config;

/**
 * A problem found while loading configs.
 *
 * @param severity error (the entry was not loaded) or warning (loaded, but check it)
 * @param file     config file relative to the plugin folder, e.g. {@code profiles/meat.yml}
 * @param entry    id of the profile, preset or group the problem belongs to; {@code null} for file-level problems
 * @param message  what is wrong
 */
public record ConfigIssue(Severity severity, String file, String entry, String message) {

    /** How serious an issue is. */
    public enum Severity {
        /** The entry (or the whole file) was not loaded. */
        ERROR,
        /** The entry was loaded, but something is suspicious or was adjusted. */
        WARNING
    }

    /** One-line text for the console log. */
    public String format() {
        return file + (entry == null ? "" : " [" + entry + "]") + ": " + message;
    }
}
