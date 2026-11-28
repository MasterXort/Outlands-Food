package ru.outlands.food.config;

/** Answer of an {@link ItemKeyChecker}. */
public enum ItemExistence {
    /** The item exists. */
    EXISTS,
    /** The item definitely does not exist: the config entry using it is rejected. */
    MISSING,
    /** Cannot be decided yet (e.g. Nexo items are not loaded): the entry is accepted for now. */
    UNKNOWN
}
