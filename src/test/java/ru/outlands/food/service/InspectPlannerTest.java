package ru.outlands.food.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;
import ru.outlands.food.core.SpoilCurve;
import ru.outlands.food.core.SpoilData;
import ru.outlands.food.core.SpoilMath;
import ru.outlands.food.core.StageBounds;
import ru.outlands.food.core.TagState;
import ru.outlands.food.service.InspectPlan.Change;

class InspectPlannerTest {

    private static final long LIFETIME = 1_000_000L;
    private static final long BATCH = 1_000L;
    private static final long NOW = 10_000_123L;
    private static final Spoilable BREAD = new Spoilable("bread",
            new SpoilCurve(LIFETIME, StageBounds.of(83, 750, 917, 1000), BATCH),
            List.of("fresh", "stale", "old", "spoiled"));

    private static SpoilData data(long ageMs, String shown) {
        return new SpoilData("bread", NOW - ageMs, 1.0, shown);
    }

    private static InspectPlan plan(TagState state, double expectedRate, boolean displayPresent) {
        return InspectPlanner.plan(BREAD, state, NOW, expectedRate, stage -> displayPresent);
    }

    @Test
    void unmarkedItemIsMarkedFreshAtTheRoundedNow() {
        InspectPlan plan = plan(new TagState.Absent(), 1.0, false);
        assertEquals(Change.MARKED, plan.change());
        assertEquals(SpoilMath.roundDownToBatch(NOW, BATCH), plan.data().anchor());
        assertEquals(1.0, plan.data().rate());
        assertEquals("bread", plan.data().profile());
        assertEquals(0, plan.stageIndex());
        assertTrue(plan.rewriteDisplay());
        assertEquals("fresh", plan.data().shownStage());
        assertTrue(plan.needsWrite());
    }

    @Test
    void corruptMarkIsReplacedByAFreshOne() {
        InspectPlan plan = plan(new TagState.Corrupt("anchor is missing"), 1.0, true);
        assertEquals(Change.REMARKED, plan.change());
        assertEquals(SpoilMath.roundDownToBatch(NOW, BATCH), plan.data().anchor());
        assertTrue(plan.needsWrite());
    }

    @Test
    void markOfANewerFormatIsLeftAlone() {
        InspectPlan plan = plan(new TagState.Unsupported(2), 1.0, true);
        assertEquals(Change.SKIPPED, plan.change());
        assertNull(plan.data());
        assertFalse(plan.rewriteDisplay());
        assertFalse(plan.needsWrite());
    }

    @Test
    void upToDateItemNeedsNothing() {
        SpoilData current = data(500_000, "stale");
        InspectPlan plan = plan(new TagState.Present(current), 1.0, true);
        assertEquals(Change.NONE, plan.change());
        assertEquals(1, plan.stageIndex());
        assertFalse(plan.rewriteDisplay());
        assertFalse(plan.needsWrite());
        assertEquals(current, plan.data());
    }

    @Test
    void newStageRewritesTheDisplayAndRemembersTheStage() {
        InspectPlan plan = plan(new TagState.Present(data(800_000, "stale")), 1.0, true);
        assertEquals(Change.NONE, plan.change());
        assertEquals(2, plan.stageIndex());
        assertTrue(plan.rewriteDisplay());
        assertEquals("old", plan.data().shownStage());
        assertTrue(plan.needsWrite());
    }

    @Test
    void stageComparisonDoesNotLookAtTheLoreWhenTheStageChanged() {
        InspectPlan plan = InspectPlanner.plan(BREAD, new TagState.Present(data(800_000, "stale")), NOW, 1.0,
                stage -> {
                    throw new AssertionError("lore must not be read");
                });
        assertTrue(plan.rewriteDisplay());
    }

    @Test
    void missingShownStageRewritesTheDisplay() {
        InspectPlan plan = plan(new TagState.Present(data(500_000, null)), 1.0, true);
        assertTrue(plan.rewriteDisplay());
        assertEquals("stale", plan.data().shownStage());
    }

    @Test
    void loreOverwrittenByAnotherPluginIsRestored() {
        SpoilData current = data(500_000, "stale");
        InspectPlan plan = plan(new TagState.Present(current), 1.0, false);
        assertEquals(Change.NONE, plan.change());
        assertTrue(plan.rewriteDisplay());
        assertEquals(current, plan.data());
        assertTrue(plan.needsWrite());
    }

    @Test
    void rateMismatchSettlesWithoutChangingTheAge() {
        SpoilData old = new SpoilData("bread", NOW - 100_000, 2.0, "fresh");
        InspectPlan plan = plan(new TagState.Present(old), 1.0, true);
        assertEquals(Change.SETTLED, plan.change());
        assertEquals(SpoilMath.settle(old.anchor(), 2.0, 1.0, NOW, BATCH), plan.data().anchor());
        assertEquals(1.0, plan.data().rate());
        long ageBefore = SpoilMath.ageMillis(old.anchor(), 2.0, NOW);
        long ageAfter = SpoilMath.ageMillis(plan.data().anchor(), 1.0, NOW);
        assertTrue(ageAfter >= ageBefore, "settle may only age the food");
        assertTrue(plan.needsWrite());
    }

    @Test
    void profileChangeKeepsTheAnchorAndUpdatesTheId() {
        SpoilData renamed = new SpoilData("old_bread_profile", NOW - 500_000, 1.0, "stale");
        InspectPlan plan = plan(new TagState.Present(renamed), 1.0, true);
        assertEquals(Change.PROFILE_UPDATED, plan.change());
        assertEquals("bread", plan.data().profile());
        assertEquals(renamed.anchor(), plan.data().anchor());
        assertTrue(plan.needsWrite());
    }

    @Test
    void rottenFoodHasNoStageAndIsNotRewritten() {
        SpoilData current = data(LIFETIME, "spoiled");
        InspectPlan plan = plan(new TagState.Present(current), 1.0, true);
        assertEquals(SpoilMath.NO_STAGE, plan.stageIndex());
        assertFalse(plan.rewriteDisplay());
        assertEquals(Change.NONE, plan.change());
        assertEquals(current, plan.data());
    }

    @Test
    void anchorInTheFutureIsFresh() {
        SpoilData future = new SpoilData("bread", NOW + 5_000_000, 1.0, "fresh");
        InspectPlan plan = plan(new TagState.Present(future), 1.0, true);
        assertEquals(0, plan.stageIndex());
        assertFalse(plan.rewriteDisplay());
    }

    @Test
    void expectedRateThatCannotBeSettledToIsAnError() {
        SpoilData old = new SpoilData("bread", NOW - 100_000, 1.0, "fresh");
        assertThrows(IllegalArgumentException.class, () -> plan(new TagState.Present(old), 0.0, true));
    }
}
