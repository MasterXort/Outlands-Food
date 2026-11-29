package ru.outlands.food.command;

import java.util.Optional;
import ru.outlands.food.api.StageInfo;

/** What {@code /outlands-food info} knows about the held item (see {@link InfoPlanner}). */
public sealed interface ItemInfo {

    /**
     * Food with a valid mark.
     *
     * @param profile         profile id
     * @param progressPermille progress now, 1000 or more when rotten
     * @param stage           the stage now; empty when the food is rotten
     * @param rate            spoilage rate stored in the mark
     * @param anchor          anchor stored in the mark, epoch ms
     */
    record Marked(String profile, int progressPermille, Optional<StageInfo> stage, double rate, long anchor)
            implements ItemInfo {
    }

    /**
     * Food that has no usable mark: it counts as fresh and is marked at its first inspection.
     *
     * @param profile profile id
     * @param stage   the first stage
     * @param corrupt {@code true} if there is a mark of ours that is damaged (it will be rewritten)
     */
    record Unmarked(String profile, StageInfo stage, boolean corrupt) implements ItemInfo {
    }

    /**
     * Food with a mark written by a newer plugin version; it is left alone and cannot be read.
     *
     * @param profile profile id
     * @param version the {@code data_version} of the mark
     */
    record Unreadable(String profile, int version) implements ItemInfo {
    }
}
