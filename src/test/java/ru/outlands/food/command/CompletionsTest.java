package ru.outlands.food.command;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import ru.outlands.food.core.SpoilCurve;
import ru.outlands.food.core.StageBounds;
import ru.outlands.food.service.Spoilable;

class CompletionsTest {

    private static final Spoilable BREAD = new Spoilable("bread",
            new SpoilCurve(3_600_000L, StageBounds.of(83, 750, 917, 1000), 1),
            List.of("fresh", "stale", "old", "spoiled"));

    @Test
    void forSetOffersTheStageIdsThenTheFixedPercents() {
        assertEquals(List.of("fresh", "stale", "old", "spoiled", "0%", "50%", "100%"),
                Completions.forSet(Optional.of(BREAD)));
    }

    @Test
    void forSetOffersNothingWhenTheHandHoldsNoFood() {
        assertTrue(Completions.forSet(Optional.empty()).isEmpty());
    }

    @Test
    void matchingKeepsTheCandidatesThatStartWithTheTypedText() {
        assertEquals(List.of("stale"), Completions.matching(Completions.forSet(Optional.of(BREAD)), "st"));
        assertEquals(List.of("50%"), Completions.matching(Completions.forSet(Optional.of(BREAD)), "5"));
    }

    @Test
    void matchingIgnoresCase() {
        assertEquals(List.of("spoiled"), Completions.matching(List.of("fresh", "spoiled"), "SPO"));
    }

    @Test
    void matchingWithNothingTypedKeepsEverything() {
        assertEquals(List.of("a", "b"), Completions.matching(List.of("a", "b"), ""));
    }
}
