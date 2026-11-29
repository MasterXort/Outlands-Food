package ru.outlands.food.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import ru.outlands.food.core.CraftPlanner;
import ru.outlands.food.core.Ingredient;
import ru.outlands.food.core.SpoilData;

/**
 * Crafting (spec 9.2): the result gets the average progress of the edible ingredients. The decision is made by
 * {@link CraftPlanner}; this class reads the grid and writes the result.
 */
public final class CraftingService {

    private final SpoilService service;

    /** Creates the service. */
    public CraftingService(SpoilService service) {
        this.service = service;
    }

    /**
     * Marks a copy of a crafting result.
     *
     * @param result the result of the recipe; not modified
     * @param matrix the crafting grid; empty slots may be {@code null}; ingredients are not modified or marked
     * @param place  the crafting inventory, for the rate of the place
     * @return the marked copy, or empty if the result has no profile (nothing to mark)
     */
    public Optional<ItemStack> markedResult(ItemStack result, ItemStack[] matrix, Inventory place) {
        Optional<Spoilable> target = service.spoilableOf(result);
        if (target.isEmpty()) {
            return Optional.empty();
        }
        List<Ingredient> ingredients = new ArrayList<>();
        for (ItemStack item : matrix) {
            if (item != null && !item.isEmpty()) {
                ingredients.add(service.ingredientOf(item));
            }
        }
        SpoilData data = CraftPlanner.plan(ingredients, target.get().profileId(), target.get().curve(),
                service.now(), service.rateFor(place));
        ItemStack marked = result.clone();
        return service.stamp(marked, data) ? Optional.of(marked) : Optional.empty();
    }
}
