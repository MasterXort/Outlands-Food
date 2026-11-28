package ru.outlands.food.config;

/** A single invalid value or entry in a config file. The message is meant to be shown to the server admin. */
public final class ConfigException extends RuntimeException {

    /**
     * Creates the exception.
     *
     * @param message what is wrong, in plain words
     */
    public ConfigException(String message) {
        super(message);
    }
}
