package ru.outlands.food.command;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

import java.util.List;
import org.junit.jupiter.api.Test;
import ru.outlands.food.core.SpoilCurve;
import ru.outlands.food.core.StageBounds;
import ru.outlands.food.service.Spoilable;

class SetArgumentTest {

    /** Stages start at 0, 83, 750, 917 permille. */
    private static final Spoilable BREAD = new Spoilable("bread",
            new SpoilCurve(3_600_000L, StageBounds.of(83, 750, 917, 1000), 1),
            List.of("fresh", "stale", "old", "spoiled"));

    private static int permille(String text) {
        return assertInstanceOf(SetArgument.Value.class, SetArgument.parse(text, BREAD)).permille();
    }

    private static void assertInvalid(String text) {
        SetArgument.Invalid invalid = assertInstanceOf(SetArgument.Invalid.class, SetArgument.parse(text, BREAD));
        assertEquals(text, invalid.input());
    }

    @Test
    void aStageIdMeansTheStartOfThatStage() {
        assertEquals(0, permille("fresh"));
        assertEquals(83, permille("stale"));
        assertEquals(750, permille("old"));
        assertEquals(917, permille("spoiled"));
    }

    @Test
    void aStageIdIsCaseInsensitive() {
        assertEquals(750, permille("OLD"));
    }

    @Test
    void aPercentWithOrWithoutTheSignIsExact() {
        assertEquals(83, permille("8.3%"));
        assertEquals(83, permille("8.3"));
        assertEquals(500, permille("50"));
        assertEquals(0, permille("0%"));
        assertEquals(1000, permille("100%"));
    }

    @Test
    void aCommaIsAcceptedAsTheDecimalSeparator() {
        assertEquals(83, permille("8,3%"));
    }

    @Test
    void surroundingSpacesAreIgnored() {
        assertEquals(500, permille("  50%  "));
        assertEquals(83, permille(" stale "));
    }

    @Test
    void moreThanOneDecimalIsRoundedToTenthsLikeInTheConfig() {
        assertEquals(84, permille("8.37%"));
    }

    @Test
    void aStageIdWinsOverAPercentWithTheSameText() {
        Spoilable numeric = new Spoilable("odd", new SpoilCurve(3_600_000L, StageBounds.of(500, 1000), 1),
                List.of("a", "50"));
        assertEquals(500, assertInstanceOf(SetArgument.Value.class, SetArgument.parse("50", numeric)).permille());
    }

    @Test
    void anUnknownStageIsInvalid() {
        assertInvalid("rotten");
    }

    @Test
    void aPercentOutOfRangeIsInvalid() {
        assertInvalid("100.1%");
        assertInvalid("101");
        assertInvalid("-5");
    }

    @Test
    void garbageAndEmptyAreInvalid() {
        assertInvalid("abc");
        assertInvalid("8.3.1");
        assertInvalid("");
        assertInvalid("   ");
    }
}
