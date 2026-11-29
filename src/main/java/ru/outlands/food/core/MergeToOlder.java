package ru.outlands.food.core;

/**
 * "Merge to the older" for stacks that have to share one mark, e.g. a furnace output slot (spec 9.1).
 */
public final class MergeToOlder {

    private MergeToOlder() {
    }

    /**
     * The mark with the greater age at {@code now}; on a tie the first argument, so an equal mark is never rewritten.
     *
     * @param first  e.g. the stack already in the slot
     * @param second e.g. the new result
     * @param nowMs  spoilage time from the {@code SpoilClock}
     * @return one of the two arguments (not a copy)
     */
    public static SpoilData choose(SpoilData first, SpoilData second, long nowMs) {
        long firstAge = SpoilMath.ageMillis(first.anchor(), first.rate(), nowMs);
        long secondAge = SpoilMath.ageMillis(second.anchor(), second.rate(), nowMs);
        return secondAge > firstAge ? second : first;
    }
}
