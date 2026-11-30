package ru.outlands.food.core;

import java.util.Optional;
import java.util.Set;

/**
 * Whether a shop takes a piece of food in a trade, judged by its stage ({@code shopkeepers.refuse_stages}).
 */
public final class TradeStagePolicy {

    private TradeStagePolicy() {
    }

    /**
     * Decides.
     *
     * @param refusedStages ids of the refused stages; empty = every stage is taken
     * @param stageId       id of the current stage of the food; empty if it has none (not food of ours, an unreadable
     *                      mark, or already rotten)
     * @param rotten        whether the food is 100% spoiled and not yet turned into rot: it is refused as soon as
     *                      anything is refused, because it is worse than every stage
     * @return {@code true} if the shop must not take the food
     */
    public static boolean refuses(Set<String> refusedStages, Optional<String> stageId, boolean rotten) {
        if (refusedStages.isEmpty()) {
            return false;
        }
        return rotten || stageId.map(refusedStages::contains).orElse(false);
    }
}
