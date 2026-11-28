package ru.outlands.food.core;

import org.bukkit.inventory.ItemStack;
import ru.outlands.food.config.model.ItemKey;
import ru.outlands.food.integration.NexoIdResolver;

/**
 * Item key of an item stack (spec 4): {@code nexo:<id>} for a Nexo item, otherwise {@code minecraft:<material>}.
 *
 * <p>A Nexo item is never reported under its base material, so it cannot pick up the profile of that material.
 */
public final class ItemIdentity {

    private final NexoIdResolver nexo;

    /**
     * Creates the resolver.
     *
     * @param nexo finds the Nexo id of an item; {@link NexoIdResolver#NONE} when Nexo is not used
     */
    public ItemIdentity(NexoIdResolver nexo) {
        this.nexo = nexo;
    }

    /** Key of a stack; the stack must not be air. */
    public ItemKey keyOf(ItemStack item) {
        return keyOf(item.getType().getKey().getKey(), nexo.idOf(item));
    }

    /**
     * Builds a key from already known parts.
     *
     * @param materialId lower-case material id, {@code bread}
     * @param nexoId     Nexo id, or {@code null} / blank for a non-Nexo item
     */
    public static ItemKey keyOf(String materialId, String nexoId) {
        if (nexoId != null && !nexoId.isBlank()) {
            return new ItemKey(ItemKey.Namespace.NEXO, nexoId);
        }
        return new ItemKey(ItemKey.Namespace.MINECRAFT, materialId);
    }
}
