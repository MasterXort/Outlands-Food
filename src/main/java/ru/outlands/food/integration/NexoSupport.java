package ru.outlands.food.integration;

import com.nexomc.nexo.api.NexoItems;
import com.nexomc.nexo.items.ItemBuilder;
import io.papermc.paper.datacomponent.DataComponentTypes;
import java.util.function.Function;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import ru.outlands.food.config.ItemKeyChecker;
import ru.outlands.food.config.NexoAwareItemKeyChecker;
import ru.outlands.food.service.FoodComponentApplier.Base;
import ru.outlands.food.service.ItemKeyFactory;
import ru.outlands.food.service.NexoItemKeyFactory;

/**
 * The one entry to Nexo (spec 13.1): item ids, prototypes for food components, item factory and key checking.
 *
 * <p>Uses Nexo classes everywhere, so it is created only when the Nexo plugin is enabled. The rest of the plugin
 * sees plain interfaces ({@link NexoIdResolver}, {@link ItemKeyFactory}, {@link ItemKeyChecker}). Thin by design:
 * all decisions live in classes that run without a server.
 */
public final class NexoSupport {

    private final NexoAwareItemKeyChecker checker;

    /**
     * Connects to Nexo. If Nexo has already loaded its items (the event fired before this plugin enabled) the keys
     * are checked for real from the start; otherwise they stay unknown until {@code NexoItemsLoadedEvent}.
     *
     * @param vanilla checker for vanilla keys
     */
    public NexoSupport(ItemKeyChecker vanilla) {
        this.checker = new NexoAwareItemKeyChecker(vanilla, NexoItems::exists);
        if (!NexoItems.itemNames().isEmpty()) {
            checker.markLoaded();
        }
    }

    /** Key checker: Nexo keys are unknown until Nexo has loaded its items. */
    public NexoAwareItemKeyChecker checker() {
        return checker;
    }

    /** Finds the Nexo id of a stack ({@code NexoItems.idFromItem}). */
    public NexoIdResolver idResolver() {
        return NexoItems::idFromItem;
    }

    /** Builds {@code nexo:<id>} items. */
    public ItemKeyFactory itemFactory() {
        return new NexoItemKeyFactory();
    }

    /**
     * Prototype lookup for food components (spec 7.1): a Nexo item's base values come from
     * {@code NexoItems.itemFromId(id).build()}, never from the stack in hand. A Nexo item whose id no longer exists
     * gets an empty prototype (the applier leaves it alone); other items go to {@code vanilla}.
     *
     * @param vanilla lookup for non-Nexo items
     * @return the combined lookup
     */
    public Function<ItemStack, Base> prototypes(Function<ItemStack, Base> vanilla) {
        return item -> {
            String id = NexoItems.idFromItem(item);
            if (id == null) {
                return vanilla.apply(item);
            }
            ItemBuilder builder = NexoItems.itemFromId(id);
            if (builder == null) {
                return new Base(null, null);
            }
            ItemStack prototype = builder.build();
            return new Base(prototype.getData(DataComponentTypes.FOOD), prototype.getData(DataComponentTypes.CONSUMABLE));
        };
    }

    /**
     * Starts listening to {@code NexoItemsLoadedEvent}. On every event (also after {@code /nexo reload}) Nexo keys
     * become checkable and {@code reload} runs.
     *
     * @param plugin owner of the listener
     * @param reload loads the configs again and applies them; runs on the thread the event fires on
     */
    public void listen(Plugin plugin, Runnable reload) {
        plugin.getServer().getPluginManager().registerEvents(new NexoLoadedListener(checker, reload), plugin);
    }
}
