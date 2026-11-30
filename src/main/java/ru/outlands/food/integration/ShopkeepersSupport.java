package ru.outlands.food.integration;

import com.nisovin.shopkeepers.api.ShopkeepersAPI;
import com.nisovin.shopkeepers.api.events.ShopkeeperEditedEvent;
import com.nisovin.shopkeepers.api.events.ShopkeeperTradeEvent;
import com.nisovin.shopkeepers.api.events.UpdateItemEvent;
import com.nisovin.shopkeepers.api.shopkeeper.Shopkeeper;
import com.nisovin.shopkeepers.api.shopkeeper.TradingRecipe;
import com.nisovin.shopkeepers.api.util.UnmodifiableItemStack;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Stream;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import ru.outlands.food.api.OutlandsFoodApi;
import ru.outlands.food.api.StageInfo;
import ru.outlands.food.command.MessageKeys;
import ru.outlands.food.command.Messages;
import ru.outlands.food.core.TradeStagePolicy;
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
 * <p>Food of a refused stage ({@code shopkeepers.refuse_stages}, by default {@code spoiled}) is not taken in a trade:
 * the trade is cancelled and the player is told why. With clean templates every food of the right item would
 * otherwise be bought at the price of fresh.
 *
 * <p>Uses Shopkeepers classes everywhere, so it is created only when the Shopkeepers plugin is enabled.
 */
public final class ShopkeepersSupport implements Listener {

    private final Plugin plugin;
    private final StripService stripper;
    private final OutlandsFoodApi api;
    private final Supplier<Set<String>> refusedStages;
    private final Supplier<Messages> messages;

    /**
     * Creates the hook.
     *
     * @param refusedStages the refused stage ids now in the config (read on every trade: reload changes them)
     * @param messages      the texts now in use
     */
    public ShopkeepersSupport(Plugin plugin, StripService stripper, OutlandsFoodApi api,
                              Supplier<Set<String>> refusedStages, Supplier<Messages> messages) {
        this.plugin = plugin;
        this.stripper = stripper;
        this.api = api;
        this.refusedStages = refusedStages;
        this.messages = messages;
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

    /** A player offers food: refuse the trade if its stage is on the list. */
    @EventHandler(ignoreCancelled = true)
    public void onTrade(ShopkeeperTradeEvent event) {
        Set<String> refused = refusedStages.get();
        if (refused.isEmpty()) {
            return;
        }
        Stream.of(event.getOfferedItem1(), event.getOfferedItem2())
                .filter(item -> item != null)
                .map(item -> refusal(item.copy(), refused))
                .flatMap(Optional::stream)
                .findFirst()
                .ifPresent(stage -> {
                    event.setCancelled(true);
                    messages.get().send(event.getPlayer(), MessageKeys.SHOPKEEPERS_REFUSED,
                            Placeholder.unparsed("stage", stage));
                });
    }

    /** The reason to refuse an offered stack: its stage id (or {@code rot}), empty if the shop may take it. */
    private Optional<String> refusal(ItemStack item, Set<String> refused) {
        Optional<String> stage = api.getStage(item).map(StageInfo::id);
        boolean rotten = stage.isEmpty() && api.getProgress(item).orElse(0) >= 1000;
        return TradeStagePolicy.refuses(refused, stage, rotten) ? Optional.of(stage.orElse("rot")) : Optional.empty();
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
