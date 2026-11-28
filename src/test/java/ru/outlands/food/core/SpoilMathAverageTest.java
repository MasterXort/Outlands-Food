package ru.outlands.food.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

class SpoilMathAverageTest {

    @Test
    void averagesTheEdibleIngredients() {
        assertEquals(200, SpoilMath.averageProgressPermille(
                List.of(Ingredient.edible(100), Ingredient.edible(300))));
    }

    @Test
    void inedibleIngredientsAreNotCounted() {
        // a bowl and wheat do not drag the average down
        assertEquals(400, SpoilMath.averageProgressPermille(
                List.of(Ingredient.edible(400), Ingredient.inedible(), Ingredient.inedible())));
    }

    @Test
    void unmarkedEdibleIngredientsCountAsFresh() {
        assertEquals(300, SpoilMath.averageProgressPermille(
                List.of(Ingredient.edible(600), Ingredient.unmarked())));
    }

    @Test
    void noEdibleIngredientsGiveAFreshResult() {
        assertEquals(0, SpoilMath.averageProgressPermille(List.of(Ingredient.inedible(), Ingredient.inedible())));
        assertEquals(0, SpoilMath.averageProgressPermille(List.of()));
    }

    @Test
    void theAverageIsFloored() {
        assertEquals(1, SpoilMath.averageProgressPermille(List.of(Ingredient.edible(2), Ingredient.edible(1))));
        assertEquals(0, SpoilMath.averageProgressPermille(
                List.of(Ingredient.edible(1), Ingredient.edible(0), Ingredient.edible(0))));
    }

    @Test
    void theSumDoesNotOverflow() {
        assertEquals(Integer.MAX_VALUE, SpoilMath.averageProgressPermille(
                List.of(Ingredient.edible(Integer.MAX_VALUE), Ingredient.edible(Integer.MAX_VALUE))));
    }
}
