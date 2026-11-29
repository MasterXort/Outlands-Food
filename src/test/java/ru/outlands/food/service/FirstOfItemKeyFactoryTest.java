package ru.outlands.food.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import ru.outlands.food.config.model.ItemKey;

/** A real {@code ItemStack} cannot exist without a server, so only the empty answers and the call order are checked. */
class FirstOfItemKeyFactoryTest {

    private static final ItemKey KEY = ItemKey.parse("nexo:rotten_bread");

    @Test
    void asksEveryFactoryInOrderWhenNoneCanBuild() {
        List<String> calls = new ArrayList<>();
        FirstOfItemKeyFactory factory = new FirstOfItemKeyFactory(List.of(
                key -> {
                    calls.add("first");
                    return Optional.empty();
                },
                key -> {
                    calls.add("second");
                    return Optional.empty();
                }));
        assertTrue(factory.create(KEY).isEmpty());
        assertEquals(List.of("first", "second"), calls);
    }

    @Test
    void emptyListBuildsNothing() {
        assertTrue(new FirstOfItemKeyFactory(List.of()).create(KEY).isEmpty());
    }
}
