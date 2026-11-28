package ru.outlands.food.service;

import java.util.Optional;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import ru.outlands.food.config.model.Profile;
import ru.outlands.food.config.model.Stage;

/**
 * Extension points of {@link SpoilService#inspect}, filled in by later stages. Both default to doing nothing.
 */
public interface StageHooks {

    /** Hooks that do nothing. */
    StageHooks NONE = new StageHooks() { };

    /**
     * Called after the lore of an item was rewritten for a stage: the place where the food components
     * ({@code food}, {@code consumable}) of that stage are applied (spec 7.1, stage 5).
     */
    default void onStageDisplayed(ItemStack item, Profile profile, Stage stage) {
    }

    /**
     * Called when an item reached 100% spoilage and its slot is known (spec 8, stage 6). The food is still the food
     * at this point.
     *
     * @param food    the rotten stack, not to be modified
     * @param profile its profile
     * @param place   the inventory it lies in, for items that do not fit into the replacement
     * @return the stack that replaces the food in its slot, or empty to leave the food as it is
     */
    default Optional<ItemStack> onRotten(ItemStack food, Profile profile, Inventory place) {
        return Optional.empty();
    }
}
