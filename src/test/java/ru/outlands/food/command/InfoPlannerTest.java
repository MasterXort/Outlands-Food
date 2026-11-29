package ru.outlands.food.command;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;
import ru.outlands.food.api.StageInfo;
import ru.outlands.food.core.SpoilCurve;
import ru.outlands.food.core.SpoilData;
import ru.outlands.food.core.StageBounds;
import ru.outlands.food.core.TagState;
import ru.outlands.food.service.Spoilable;

class InfoPlannerTest {

    /** Lifetime one hour, stages start at 0, 83, 750, 917 permille. */
    private static final Spoilable BREAD = new Spoilable("bread",
            new SpoilCurve(3_600_000L, StageBounds.of(83, 750, 917, 1000), 1),
            List.of("fresh", "stale", "old", "spoiled"));
    private static final long NOW = 10_000_000L;

    private static TagState.Present marked(long anchor, double rate) {
        return new TagState.Present(new SpoilData("bread", anchor, rate, "stale"));
    }

    @Test
    void aMarkedItemReportsProgressStageRateAndAnchor() {
        ItemInfo info = InfoPlanner.describe(BREAD, marked(NOW - 1_800_000L, 1.0), NOW);
        ItemInfo.Marked m = assertInstanceOf(ItemInfo.Marked.class, info);
        assertEquals("bread", m.profile());
        assertEquals(500, m.progressPermille());
        assertEquals(new StageInfo("stale", 1, 83, 750), m.stage().orElseThrow());
        assertEquals(1.0, m.rate());
        assertEquals(NOW - 1_800_000L, m.anchor());
    }

    @Test
    void theRateSpeedsUpTheAge() {
        ItemInfo.Marked m = assertInstanceOf(ItemInfo.Marked.class,
                InfoPlanner.describe(BREAD, marked(NOW - 900_000L, 2.0), NOW));
        assertEquals(500, m.progressPermille());
    }

    @Test
    void rottenFoodHasNoStage() {
        ItemInfo.Marked m = assertInstanceOf(ItemInfo.Marked.class,
                InfoPlanner.describe(BREAD, marked(NOW - 3_600_000L, 1.0), NOW));
        assertEquals(1000, m.progressPermille());
        assertTrue(m.stage().isEmpty());
    }

    @Test
    void foodWithoutAMarkIsFreshAndNotCorrupt() {
        ItemInfo.Unmarked u = assertInstanceOf(ItemInfo.Unmarked.class,
                InfoPlanner.describe(BREAD, new TagState.Absent(), NOW));
        assertEquals("bread", u.profile());
        assertEquals(new StageInfo("fresh", 0, 0, 83), u.stage());
        assertEquals(false, u.corrupt());
    }

    @Test
    void aCorruptMarkIsReportedAsUnmarkedAndCorrupt() {
        ItemInfo.Unmarked u = assertInstanceOf(ItemInfo.Unmarked.class,
                InfoPlanner.describe(BREAD, new TagState.Corrupt("anchor missing"), NOW));
        assertEquals(true, u.corrupt());
    }

    @Test
    void aMarkOfANewerVersionIsReportedAsUnreadable() {
        ItemInfo.Unreadable u = assertInstanceOf(ItemInfo.Unreadable.class,
                InfoPlanner.describe(BREAD, new TagState.Unsupported(2), NOW));
        assertEquals("bread", u.profile());
        assertEquals(2, u.version());
    }
}
