package ru.outlands.food.integration;

import com.nisovin.shopkeepers.api.ShopkeepersAPI;
import com.nisovin.shopkeepers.api.events.ShopkeeperEditedEvent;
import com.nisovin.shopkeepers.api.events.ShopkeeperTradeEvent;
import com.nisovin.shopkeepers.api.events.UpdateItemEvent;
import com.nisovin.shopkeepers.api.shopkeeper.Shopkeeper;
import com.nisovin.shopkeepers.api.shopkeeper.TradingRecipe;
import com.nisovin.shopkeepers.api.shopkeeper.player.PlayerShopkeeper;
import com.nisovin.shopkeepers.api.shopkeeper.player.sell.SellingPlayerShopkeeper;
import com.nisovin.shopkeepers.api.shopkeeper.player.trade.TradingPlayerShopkeeper;
import com.nisovin.shopkeepers.api.util.UnmodifiableItemStack;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Stream;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import ru.outlands.food.command.MessageKeys;
import ru.outlands.food.command.Messages;
import ru.outlands.food.service.StripService;

/**
 * Keeps the trade templates of Shopkeepers clean and lets player shops sell food from their chests (spec 10).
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
 * <p>Food in the stock chest of a player shop carries our mark, so it would never equal the clean template. The
 * {@link FoodStockPolicy} registered here tells the shop which stacks are stock (the same item, not of a refused stage)
 * and hands them out oldest first. The buyer gets a copy of the oldest stack that was used, with its mark, not the
 * clean template (so the age of the stock is carried over).
 *
 * <p>Uses Shopkeepers classes everywhere, so it is created only when the Shopkeepers plugin is enabled.
 */
public final class ShopkeepersSupport implements Listener {

    private final Plugin plugin;
    private final StripService stripper;
    private final FoodStockPolicy stockPolicy;
    private final Supplier<Set<String>> refusedStages;
    private final Supplier<Messages> messages;

    /**
     * Creates the hook.
     *
     * @param refusedStages the refused stage ids now in the config (read on every trade: reload changes them)
     * @param messages      the texts now in use
     */
    public ShopkeepersSupport(Plugin plugin, StripService stripper, FoodStockPolicy stockPolicy,
                              Supplier<Set<String>> refusedStages, Supplier<Messages> messages) {
        this.plugin = plugin;
        this.stripper = stripper;
        this.stockPolicy = stockPolicy;
        this.refusedStages = refusedStages;
        this.messages = messages;
    }

    /**
     * Registers the listener and the stock policy, and cleans the templates that exist now (next tick, when
     * Shopkeepers has loaded them).
     */
    public void start() {
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        ShopkeepersAPI.setStockItemPolicy(stockPolicy);
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            int cleaned = ShopkeepersAPI.updateItems();
            if (cleaned > 0) {
                plugin.getLogger().info("Shopkeepers: marks removed from " + cleaned + " stored item(s)");
            }
        });
    }

    /** Takes the stock policy back (plugin disable), unless another plugin has replaced it meanwhile. */
    public void stop() {
        if (ShopkeepersAPI.getStockItemPolicy() == stockPolicy) {
            ShopkeepersAPI.setStockItemPolicy(null);
        }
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
                .map(item -> stockPolicy.refusal(item.copy()))
                .flatMap(Optional::stream)
                .findFirst()
                .ifPresent(stage -> {
                    event.setCancelled(true);
                    messages.get().send(event.getPlayer(), MessageKeys.SHOPKEEPERS_REFUSED,
                            Placeholder.unparsed("stage", stage));
                });
    }

    /**
     * The buyer gets the real stack from the chest: the shop takes the goods from the oldest stack first, so the result
     * carries the mark of the oldest stack there was before this trade. The amount and the form come from the recipe.
     *
     * <p>Runs after the other handlers ({@code HIGH}); the shop removes the stock by the recipe's own result item, so
     * changing the result here does not change what is taken from the chest. Shops that give no stock (admin shops,
     * buying shops, books) are left alone.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onTradeResult(ShopkeeperTradeEvent event) {
        Shopkeeper shop = event.getShopkeeper();
        if (event.isResultItemAltered() || !(shop instanceof SellingPlayerShopkeeper
                || shop instanceof TradingPlayerShopkeeper)) {
            return;
        }
        UnmodifiableItemStack recipeResult = event.getTradingRecipe().getResultItem();
        if (recipeResult == null) {
            return;
        }
        stockPolicy.resultFor(recipeResult.copy(), ((PlayerShopkeeper) shop).getStockContainerContents())
                .ifPresent(result -> event.setResultItem(UnmodifiableItemStack.ofNonNull(result)));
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
