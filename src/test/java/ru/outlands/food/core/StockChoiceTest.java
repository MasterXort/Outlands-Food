package ru.outlands.food.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import org.junit.jupiter.api.Test;

class StockChoiceTest {

    /** A stand-in for a stack: the item, and what its mark says (no stage and no anchor = no readable mark). */
    private record Stack(String item, String stage, boolean rotten, Long anchor) {

        static Stack food(String stage, long anchor) {
            return new Stack("apple", stage, false, anchor);
        }

        static Stack unmarked() {
            return new Stack("apple", null, false, null);
        }
    }

    private static StockChoice<Stack> rules(Set<String> refused) {
        return new StockChoice<>((template, stock) -> template.item().equals(stock.item()),
                s -> new StockChoice.Facts(Optional.ofNullable(s.stage()), s.rotten(),
                        s.anchor() == null ? OptionalLong.empty() : OptionalLong.of(s.anchor())),
                () -> refused);
    }

    private static final Stack TEMPLATE = Stack.unmarked();

    @Test
    void sameItemOfAnyAgeIsStockWhenNothingIsRefused() {
        StockChoice<Stack> rules = rules(Set.of());
        assertTrue(rules.matches(TEMPLATE, Stack.food("fresh", 100)));
        assertTrue(rules.matches(TEMPLATE, Stack.food("old", 1)));
        assertTrue(rules.matches(TEMPLATE, Stack.unmarked()));
    }

    @Test
    void anotherItemIsNotStock() {
        assertFalse(rules(Set.of()).matches(TEMPLATE, new Stack("bread", "fresh", false, 100L)));
    }

    @Test
    void refusedStageIsNotStockButOthersAre() {
        StockChoice<Stack> rules = rules(Set.of("spoiled"));
        assertFalse(rules.matches(TEMPLATE, Stack.food("spoiled", 1)));
        assertTrue(rules.matches(TEMPLATE, Stack.food("old", 1)));
        assertTrue(rules.matches(TEMPLATE, Stack.food("fresh", 50)));
    }

    @Test
    void fullySpoiledFoodIsNotStockWhenAnythingIsRefused() {
        Stack rotten = new Stack("apple", null, true, 1L);
        assertFalse(rules(Set.of("spoiled")).matches(TEMPLATE, rotten));
        assertEquals(Optional.of("rot"), rules(Set.of("spoiled")).refusal(rotten));
    }

    @Test
    void refusalNamesTheStage() {
        assertEquals(Optional.of("spoiled"), rules(Set.of("spoiled")).refusal(Stack.food("spoiled", 1)));
        assertEquals(Optional.empty(), rules(Set.of("spoiled")).refusal(Stack.food("old", 1)));
        assertEquals(Optional.empty(), rules(Set.of()).refusal(Stack.food("spoiled", 1)));
    }

    @Test
    void refusedStagesAreReadOnEveryCall() {
        Set<String> refused = new java.util.HashSet<>();
        StockChoice<Stack> rules = rules(refused);
        Stack spoiled = Stack.food("spoiled", 1);
        assertTrue(rules.matches(TEMPLATE, spoiled));
        refused.add("spoiled");
        assertFalse(rules.matches(TEMPLATE, spoiled));
    }

    @Test
    void olderAnchorGoesFirst() {
        StockChoice<Stack> rules = rules(Set.of());
        assertTrue(rules.order(Stack.food("old", 10)) < rules.order(Stack.food("fresh", 20)));
        assertEquals(10, rules.order(Stack.food("old", 10)));
    }

    @Test
    void stackWithoutMarkIsHandedOutLast() {
        StockChoice<Stack> rules = rules(Set.of());
        assertEquals(StockChoice.LATEST, rules.order(Stack.unmarked()));
        assertTrue(rules.order(Stack.food("fresh", Long.MAX_VALUE - 1)) < rules.order(Stack.unmarked()));
    }

    @Test
    void sortingByOrderPutsTheOldestFirst() {
        StockChoice<Stack> rules = rules(Set.of());
        List<Stack> stock = new ArrayList<>(List.of(Stack.food("fresh", 300), Stack.unmarked(),
                Stack.food("old", 100), Stack.food("fresh", 200)));
        stock.sort(Comparator.comparingLong(rules::order));
        assertEquals(List.of(100L, 200L, 300L), stock.stream().limit(3).map(Stack::anchor).toList());
        assertEquals(StockChoice.LATEST, rules.order(stock.get(3)));
    }

    @Test
    void oldestIsTheMatchingStackWithTheSmallestAnchor() {
        Stack fresh = Stack.food("fresh", 300);
        Stack oldest = Stack.food("old", 100);
        Stack middle = Stack.food("fresh", 200);
        assertSame(oldest, rules(Set.of()).oldest(TEMPLATE, List.of(fresh, oldest, middle)).orElseThrow());
    }

    @Test
    void spoiledStackIsNeverTheOldestWhenRefused() {
        Stack spoiled = Stack.food("spoiled", 1);
        Stack old = Stack.food("old", 100);
        Stack fresh = Stack.food("fresh", 300);
        assertSame(old, rules(Set.of("spoiled")).oldest(TEMPLATE, List.of(fresh, spoiled, old)).orElseThrow());
    }

    @Test
    void otherItemsAreNotConsidered() {
        Stack bread = new Stack("bread", "old", false, 1L);
        Stack apple = Stack.food("fresh", 300);
        assertSame(apple, rules(Set.of()).oldest(TEMPLATE, List.of(bread, apple)).orElseThrow());
    }

    @Test
    void firstStackWinsOnATie() {
        Stack first = Stack.food("old", 100);
        Stack second = Stack.food("old", 100);
        assertSame(first, rules(Set.of()).oldest(TEMPLATE, List.of(first, second)).orElseThrow());
    }

    @Test
    void markedStackBeatsUnmarkedOne() {
        Stack unmarked = Stack.unmarked();
        Stack marked = Stack.food("fresh", 300);
        assertSame(marked, rules(Set.of()).oldest(TEMPLATE, List.of(unmarked, marked)).orElseThrow());
    }

    @Test
    void emptyWhenNothingMatches() {
        assertTrue(rules(Set.of("spoiled")).oldest(TEMPLATE, List.of(Stack.food("spoiled", 1))).isEmpty());
        assertTrue(rules(Set.of()).oldest(TEMPLATE, Collections.emptyList()).isEmpty());
    }
}
