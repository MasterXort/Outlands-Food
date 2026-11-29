package ru.outlands.food.api;

/** What {@link OutlandsFoodApi#inspect} found and did. */
public enum InspectResult {
    /**
     * Not perishable food, an empty stack, or a mark written by a newer version of the plugin. The stack was not
     * touched.
     */
    IGNORED,
    /** Perishable food that was already up to date. The stack was not touched. */
    UNCHANGED,
    /**
     * The mark, the lore line or the food components were written. If the stack is not the live stack of its slot
     * (a copy), put it back.
     */
    CHANGED,
    /**
     * The food is 100% spoiled. The mark was brought up to date if needed, but the stack was <b>not</b> converted
     * into rot: that is done by the plugin when the stack lies in an inventory it watches.
     */
    ROTTEN
}
