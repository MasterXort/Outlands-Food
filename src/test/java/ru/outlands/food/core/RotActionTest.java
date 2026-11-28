package ru.outlands.food.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class RotActionTest {

    @Test
    void compostableGroupOnComposterComposts() {
        assertEquals(RotAction.COMPOST, RotAction.choose(true, true, false));
        assertEquals(RotAction.COMPOST, RotAction.choose(true, true, true));
    }

    @Test
    void nonCompostableGroupOnComposterDoesNothing() {
        assertEquals(RotAction.NONE, RotAction.choose(true, false, true));
        assertEquals(RotAction.NONE, RotAction.choose(true, false, false));
    }

    @Test
    void elsewhereAGroupWithEmptyIntoEmpties() {
        assertEquals(RotAction.EMPTY, RotAction.choose(false, true, true));
        assertEquals(RotAction.EMPTY, RotAction.choose(false, false, true));
    }

    @Test
    void elsewhereAGroupWithoutEmptyIntoDoesNothing() {
        assertEquals(RotAction.NONE, RotAction.choose(false, true, false));
        assertEquals(RotAction.NONE, RotAction.choose(false, false, false));
    }
}
