package ru.outlands.food.core;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class TradeStagePolicyTest {

    private static final Set<String> SPOILED = Set.of("spoiled");

    @Test
    void refusesAStageThatIsInTheList() {
        assertTrue(TradeStagePolicy.refuses(SPOILED, Optional.of("spoiled"), false));
    }

    @Test
    void acceptsAStageThatIsNotInTheList() {
        assertFalse(TradeStagePolicy.refuses(SPOILED, Optional.of("old"), false));
        assertFalse(TradeStagePolicy.refuses(SPOILED, Optional.of("fresh"), false));
    }

    @Test
    void emptyListAcceptsEverythingEvenRottenFood() {
        assertFalse(TradeStagePolicy.refuses(Set.of(), Optional.of("spoiled"), false));
        assertFalse(TradeStagePolicy.refuses(Set.of(), Optional.empty(), true));
    }

    @Test
    void rottenFoodHasNoStageAndIsRefusedWhenAnythingIsRefused() {
        assertTrue(TradeStagePolicy.refuses(SPOILED, Optional.empty(), true));
    }

    @Test
    void foodWithoutStageThatIsNotRottenIsAccepted() {
        // not perishable or unreadable mark: nothing to judge, the trade is left to Shopkeepers
        assertFalse(TradeStagePolicy.refuses(SPOILED, Optional.empty(), false));
    }
}
