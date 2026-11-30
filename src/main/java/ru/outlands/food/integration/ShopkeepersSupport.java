package ru.outlands.food.integration;

import com.nisovin.shopkeepers.api.ShopkeepersAPI;
import com.nisovin.shopkeepers.api.events.ShopkeeperEditedEvent;
import com.nisovin.shopkeepers.api.events.UpdateItemEvent;
import com.nisovin.shopkeepers.api.shopkeeper.Shopkeeper;
import com.nisovin.shopkeepers.api.shopkeeper.TradingRecipe;
import com.nisovin.shopkeepers.api.util.UnmodifiableItemStack;
import java.util.stream.Stream;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import ru.outlands.food.service.StripService;

/**
 * Keeps the trade templates of Shopkeepers clean (spec 10).
 *
 * <p>A template that carries our mark (batch time, rate, shown stage in {@code custom_data}, our lore line) only
 * matches food with exactly the same mark: Shopkeepers leaves the comparison to vanilla trading, which requires every
 * component of the template to be equal. Food of another batch, or of another stage, would not be bought. So marks are
 * stripped from every item Shopkeepers stores, through its {@link UpdateItemEvent}, and the update is run after each
 * edit of a shop and once at start (for templates made before this hook existed).
 *
 * <p>Uses Shopkeepers classes everywhere, so it is created only when the Shopkeepers plugin is enabled.
 */
public final class ShopkeepersSupport implements Listener {

    private final Plugin plugin;
    private final StripService stripper;

    /** Creates the hook. */
    public ShopkeepersSupport(Plugin plugin, StripService stripper) {
        this.plugin = plugin;
        this.stripper = stripper;
    }

    /** Registers the listener and cleans the templates that exist now (next tick, when Shopkeepers has loaded them). */
    public void start() {
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            int cleaned = ShopkeepersAPI.updateItems();
            if (cleaned > 0) {
                plugin.getLogger().info("Shopkeepers: marks removed from " + cleaned + " stored item(s)");
            }
        });
    }

    /** Called by Shopkeepers for every item it stores: give back the same item without our marks. */
    @EventHandler
    public void onUpdateItem(UpdateItemEvent event) {
        ItemStack copy = event.getItem().copy();
        if (stripper.strip(copy)) {
            event.setItem(UnmodifiableItemStack.ofNonNull(copy));
        }
    }

    /**
     * A shop was edited, i.e. the editor was closed: clean its templates a tick later. The update closes the shop's
     * windows, so it is only run when a template really carries a mark.
     */
    @EventHandler
    public void onEdited(ShopkeeperEditedEvent event) {
        Shopkeeper shop = event.getShopkeeper();
        if (!carriesMark(shop)) {
            return;
        }
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (shop.isValid()) {
                shop.updateItems();
            }
        });
    }

    private boolean carriesMark(Shopkeeper shop) {
        return shop.getTradingRecipes(null).stream().flatMap(ShopkeepersSupport::items)
                .anyMatch(item -> stripper.strip(item.copy()));
    }

    private static Stream<UnmodifiableItemStack> items(TradingRecipe recipe) {
        return Stream.of(recipe.getResultItem(), recipe.getItem1(), recipe.getItem2())
                .filter(item -> item != null);
    }
}
