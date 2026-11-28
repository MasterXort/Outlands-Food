package ru.outlands.food.service;

import ru.outlands.food.core.SpoilData;
import ru.outlands.food.core.SpoilMath;

/**
 * What {@link SpoilService} has to do with an item after looking at it (spec 5).
 *
 * @param change         what happened to the mark
 * @param data           the mark to store ({@code null} only for {@link Change#SKIPPED}); already carries the new
 *                       shown stage when the display is rewritten
 * @param stageIndex     stage index of the item, {@link SpoilMath#NO_STAGE} when it is rotten, -1 when skipped
 * @param rewriteDisplay whether lore and components must be rewritten for the stage
 */
public record InspectPlan(Change change, SpoilData data, int stageIndex, boolean rewriteDisplay) {

    /** What happened to the mark. */
    public enum Change {
        /** The mark is valid as it is. */
        NONE,
        /** The item had no mark and got a fresh one. */
        MARKED,
        /** The mark was unreadable and was replaced by a fresh one. */
        REMARKED,
        /** The rate did not match the place; the anchor was recomputed with the age kept. */
        SETTLED,
        /** The item now belongs to another profile id; the anchor is kept. */
        PROFILE_UPDATED,
        /** The mark comes from a newer plugin version and is left alone. */
        SKIPPED
    }

    /** Whether the item has to be written back: the mark changed or the display is rewritten. */
    public boolean needsWrite() {
        return change != Change.SKIPPED && (change != Change.NONE || rewriteDisplay);
    }

    /** Whether the food is 100% spoiled and has to turn into rot. */
    public boolean rotten() {
        return stageIndex == SpoilMath.NO_STAGE;
    }
}
