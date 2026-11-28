package ru.outlands.food.service;

import java.util.function.IntPredicate;
import ru.outlands.food.core.SpoilCurve;
import ru.outlands.food.core.SpoilData;
import ru.outlands.food.core.SpoilMath;
import ru.outlands.food.core.TagState;
import ru.outlands.food.service.InspectPlan.Change;

/**
 * The decision part of {@code inspect} (spec 5, steps 2-6), without Bukkit: mark, settle, stage, display.
 */
public final class InspectPlanner {

    private InspectPlanner() {
    }

    /**
     * Plans what to do with one item.
     *
     * @param spoilable      the item's profile
     * @param state          what the item's tag container holds
     * @param nowMs          spoilage time from the {@code SpoilClock}
     * @param expectedRate   rate the place requires now, from the preservation provider
     * @param displayPresent tells whether our lore line of the given stage index is in place; only asked when the
     *                       shown stage is unchanged
     * @return the plan
     * @throws IllegalArgumentException if the rate has to be settled to a value that is not finite and positive
     */
    public static InspectPlan plan(Spoilable spoilable, TagState state, long nowMs, double expectedRate,
                                   IntPredicate displayPresent) {
        SpoilCurve curve = spoilable.curve();
        SpoilData data;
        Change change;
        switch (state) {
            case TagState.Unsupported ignored -> {
                return new InspectPlan(Change.SKIPPED, null, -1, false);
            }
            case TagState.Absent ignored -> {
                data = fresh(spoilable, nowMs, expectedRate);
                change = Change.MARKED;
            }
            case TagState.Corrupt ignored -> {
                data = fresh(spoilable, nowMs, expectedRate);
                change = Change.REMARKED;
            }
            case TagState.Present present -> {
                data = present.data();
                change = Change.NONE;
                if (!data.profile().equals(spoilable.profileId())) {
                    data = data.withProfile(spoilable.profileId());
                    change = Change.PROFILE_UPDATED;
                }
                if (Double.compare(data.rate(), expectedRate) != 0) {
                    long anchor = SpoilMath.settle(data.anchor(), data.rate(), expectedRate, nowMs, curve.batchMs());
                    data = data.withAnchorAndRate(anchor, expectedRate);
                    change = Change.SETTLED;
                }
            }
        }
        int progress = SpoilMath.progressPermille(data.anchor(), data.rate(), nowMs, curve.lifetimeMs());
        int stage = SpoilMath.stageIndex(curve.stages(), progress);
        if (stage == SpoilMath.NO_STAGE) {
            return new InspectPlan(change, data, stage, false);
        }
        String stageId = spoilable.stageIds().get(stage);
        boolean stageChanged = !stageId.equals(data.shownStage());
        boolean rewrite = stageChanged || !displayPresent.test(stage);
        if (stageChanged) {
            data = data.withShownStage(stageId);
        }
        return new InspectPlan(change, data, stage, rewrite);
    }

    private static SpoilData fresh(Spoilable spoilable, long nowMs, double rate) {
        long anchor = SpoilMath.roundDownToBatch(nowMs, spoilable.curve().batchMs());
        return new SpoilData(spoilable.profileId(), anchor, rate, null);
    }
}
