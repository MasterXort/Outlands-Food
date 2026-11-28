package ru.outlands.food.preservation;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ConstantPreservationProviderTest {

    @Test
    void everyPlaceSpoilsAtNormalSpeed() {
        PreservationProvider provider = new ConstantPreservationProvider();
        assertEquals(1.0, provider.rateFor(null));
    }
}
