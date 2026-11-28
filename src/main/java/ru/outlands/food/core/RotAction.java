package ru.outlands.food.core;

/** What a right click with a rot item does (spec 8). */
public enum RotAction {
    /** Nothing: the click is left to the game. */
    NONE,
    /** Take one rot item, give the group's {@code empty_into} item. */
    EMPTY,
    /** Put one rot item into the composter. */
    COMPOST;

    /**
     * Chooses the action. A click on a composter is only ever a composting attempt; any other click empties the item
     * if its group says what it empties into.
     *
     * @param onComposter  the clicked block is a composter
     * @param compostable  the rot group is {@code compostable}
     * @param hasEmptyInto the rot group has an {@code empty_into} item
     */
    public static RotAction choose(boolean onComposter, boolean compostable, boolean hasEmptyInto) {
        if (onComposter) {
            return compostable ? COMPOST : NONE;
        }
        return hasEmptyInto ? EMPTY : NONE;
    }
}
