package ru.outlands.food.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;
import ru.outlands.food.api.StageInfo;
import ru.outlands.food.core.SpoilCurve;
import ru.outlands.food.core.StageBounds;

class StageLookupTest {

    private static final Spoilable BREAD = new Spoilable("bread",
            new SpoilCurve(3_600_000L, StageBounds.of(83, 750, 917, 1000), 1),
            List.of("fresh", "stale", "old", "spoiled"));

    @Test
    void progressZeroIsTheFirstStage() {
        assertEquals(new StageInfo("fresh", 0, 0, 83), StageLookup.at(BREAD, 0).orElseThrow());
    }

    @Test
    void aThresholdBelongsToTheNextStage() {
        assertEquals(new StageInfo("fresh", 0, 0, 83), StageLookup.at(BREAD, 82).orElseThrow());
        assertEquals(new StageInfo("stale", 1, 83, 750), StageLookup.at(BREAD, 83).orElseThrow());
    }

    @Test
    void theLastStageEndsAtOneThousand() {
        assertEquals(new StageInfo("spoiled", 3, 917, 1000), StageLookup.at(BREAD, 999).orElseThrow());
    }

    @Test
    void rotHasNoStage() {
        assertTrue(StageLookup.at(BREAD, 1000).isEmpty());
        assertTrue(StageLookup.at(BREAD, 5000).isEmpty());
    }
}
