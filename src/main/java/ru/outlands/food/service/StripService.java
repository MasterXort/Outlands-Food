package ru.outlands.food.service;

import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.ItemLore;
import io.papermc.paper.persistence.PersistentDataContainerView;
import java.util.Collection;
import java.util.List;
import net.kyori.adventure.text.Component;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;

/**
 * Takes everything this plugin added off an item (spec 14 {@code strip}): the PDC mark, the stage line of the lore and
 * the food components of the stage. Used by the public API and by the {@code strip} command, to make "clean" templates.
 *
 * <p>Thin Bukkit code: the lore decision lives in {@link DisplayRenderer}.
 */
public final class StripService {

    private final SpoilService service;
    private final FoodComponentApplier applier;

    /**
     * Creates the service.
     *
     * @param service source of the PDC keys and of the display renderer of the config in use
     * @param applier gives the prototype components back
     */
    public StripService(SpoilService service, FoodComponentApplier applier) {
        this.service = service;
        this.applier = applier;
    }

    /**
     * Strips an item in place.
     *
     * <p>Nothing is read from the config's profiles: an item whose profile was removed, or a Nexo item that has no
     * profile, is stripped the same way (its mark and our lore lines are found by key and by text).
     *
     * @param item the stack, edited in place; may be {@code null}
     * @return {@code true} if the item carried a mark or a line of ours and was changed
     */
    public boolean strip(ItemStack item) {
        if (item == null || item.isEmpty()) {
            return false;
        }
        Collection<NamespacedKey> keys = service.tagKeys().all();
        PersistentDataContainerView tags = item.getPersistentDataContainer();
        boolean marked = keys.stream().anyMatch(tags::has);
        DisplayRenderer renderer = service.renderer();
        ItemLore lore = item.getData(DataComponentTypes.LORE);
        List<Component> lines = lore == null ? List.of() : lore.lines();
        boolean hasLine = renderer.hasOurs(lines);
        if (!marked && !hasLine) {
            return false;
        }
        if (marked) {
            item.editPersistentDataContainer(container -> keys.forEach(container::remove));
        }
        if (hasLine) {
            List<Component> kept = renderer.withoutOurs(lines);
            if (kept.isEmpty()) {
                item.resetData(DataComponentTypes.LORE);
            } else {
                item.setData(DataComponentTypes.LORE, ItemLore.lore(kept));
            }
        }
        applier.restore(item);
        return true;
    }
}
