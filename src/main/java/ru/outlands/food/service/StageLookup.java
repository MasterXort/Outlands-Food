package ru.outlands.food.service;

import java.util.Optional;
import ru.outlands.food.api.StageInfo;
import ru.outlands.food.core.SpoilMath;
import ru.outlands.food.core.StageBounds;

/** Finds the public {@link StageInfo} of a progress value, without Bukkit. */
public final class StageLookup {

    private StageLookup() {
    }

    /**
     * The stage a progress falls in.
     *
     * @param spoilable the item's profile
     * @param progress  progress in permille
     * @return the stage, empty from 1000 on (rot has no stage)
     */
    public static Optional<StageInfo> at(Spoilable spoilable, int progress) {
        StageBounds bounds = spoilable.curve().stages();
        int index = SpoilMath.stageIndex(bounds, progress);
        if (index == SpoilMath.NO_STAGE) {
            return Optional.empty();
        }
        return Optional.of(new StageInfo(spoilable.stageIds().get(index), index, bounds.start(index),
                bounds.end(index)));
    }
}
