package ru.outlands.food.config.model;

import java.util.Optional;

/**
 * A group of spoiled foods that all turn into one shared "rot" item.
 *
 * @param id            group id
 * @param item          the rot item
 * @param emptyInto     item given back when the rot item is right-clicked (e.g. a bowl), if any
 * @param compostable   whether the rot item can be put into a composter by hand
 * @param compostChance chance 0.0..1.0 to raise the composter level; only meaningful when {@code compostable}
 */
public record RotGroup(String id, ItemKey item, Optional<ItemKey> emptyInto, boolean compostable,
                       double compostChance) {

    /** Validates the fields. A compost chance is only checked for compostable groups. */
    public RotGroup {
        Checks.id(id, "rot group");
        if (compostable) {
            Checks.probability(compostChance, "rot group '" + id + "': compost_chance");
        }
    }
}
