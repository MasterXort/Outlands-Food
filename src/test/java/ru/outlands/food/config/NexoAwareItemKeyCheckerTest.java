package ru.outlands.food.config;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Set;
import org.junit.jupiter.api.Test;
import ru.outlands.food.config.model.ItemKey;

class NexoAwareItemKeyCheckerTest {

    private static final ItemKey RYE = ItemKey.parse("nexo:rye_bread");
    private static final ItemKey GONE = ItemKey.parse("nexo:gone");
    private static final ItemKey BREAD = ItemKey.parse("minecraft:bread");

    private final Set<String> nexoItems = Set.of("rye_bread");
    private final NexoAwareItemKeyChecker checker =
            new NexoAwareItemKeyChecker(key -> ItemExistence.MISSING, nexoItems::contains);

    @Test
    void nexoKeysAreUnknownUntilItemsAreLoaded() {
        assertEquals(ItemExistence.UNKNOWN, checker.check(RYE));
        assertEquals(ItemExistence.UNKNOWN, checker.check(GONE));
    }

    @Test
    void nexoKeysAreDecidedAfterItemsLoaded() {
        checker.markLoaded();
        assertEquals(ItemExistence.EXISTS, checker.check(RYE));
        assertEquals(ItemExistence.MISSING, checker.check(GONE));
    }

    @Test
    void existenceIsAskedAgainOnEveryCheck() {
        // /nexo reload fires the event again and the item set may have changed in between
        Set<String> changing = new java.util.HashSet<>(Set.of("rye_bread"));
        NexoAwareItemKeyChecker live = new NexoAwareItemKeyChecker(key -> ItemExistence.MISSING, changing::contains);
        live.markLoaded();
        assertEquals(ItemExistence.EXISTS, live.check(RYE));
        changing.remove("rye_bread");
        assertEquals(ItemExistence.MISSING, live.check(RYE));
    }

    @Test
    void vanillaKeysGoToTheDelegateBeforeAndAfterLoading() {
        NexoAwareItemKeyChecker vanilla =
                new NexoAwareItemKeyChecker(key -> ItemExistence.EXISTS, nexoItems::contains);
        assertEquals(ItemExistence.EXISTS, vanilla.check(BREAD));
        vanilla.markLoaded();
        assertEquals(ItemExistence.EXISTS, vanilla.check(BREAD));
    }
}
