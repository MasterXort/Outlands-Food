package ru.outlands.food.integration;

import com.nisovin.shopkeepers.api.shopkeeper.player.StockItemPolicy;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.function.Supplier;
import org.bukkit.inventory.ItemStack;
import ru.outlands.food.api.OutlandsFoodApi;
import ru.outlands.food.api.StageInfo;
import ru.outlands.food.core.StockChoice;
import ru.outlands.food.core.TagState;
import ru.outlands.food.service.SpoilService;
import ru.outlands.food.service.StripService;

/**
 * How player shops find and hand out food from their chests (the {@link StockItemPolicy} of the Shopkeepers fork).
 *
 * <p>Our mark and lore line make a stack of food differ from the clean template of a trade, so by vanilla comparison
 * marked stock would never count. Here a stack counts as stock if it is the same item as the template once our marks
 * are taken off both, and its stage is not refused ({@code shopkeepers.refuse_stages}, and 100% spoiled food). Stacks
 * are handed out oldest first, by the anchor of the mark (the stage comes from the anchor too, not from the stage
 * shown in the lore: a stack in a chest is not opened, so its lore may be out of date).
 *
 * <p>The rules are in {@link StockChoice}; this class only reads Bukkit stacks. Main thread only.
 */
public final class FoodStockPolicy implements StockItemPolicy {

    private final StockChoice<ItemStack> rules;
    private final StripService stripper;
    private final SpoilService service;
    private final OutlandsFoodApi api;

    /**
     * Creates the policy.
     *
     * @param refusedStages the refused stage ids now in the config (read on every call: reload changes them)
     */
    public FoodStockPolicy(StripService stripper, SpoilService service, OutlandsFoodApi api,
                           Supplier<Set<String>> refusedStages) {
        this.stripper = stripper;
        this.service = service;
        this.api = api;
        this.rules = new StockChoice<>(this::sameItem, this::factsOf, refusedStages);
    }

    @Override
    public boolean matches(ItemStack template, ItemStack stock) {
        return rules.matches(template, stock);
    }

    @Override
    public long order(ItemStack stock) {
        return rules.order(stock);
    }

    /** The reason to refuse a stack of food (its stage id, or {@code rot}); empty if a shop may take and give it. */
    public Optional<String> refusal(ItemStack item) {
        return rules.refusal(item);
    }

    /**
     * The stack the buyer gets in place of the clean template: a copy of the oldest stock stack that carries a mark
     * (the shop hands out oldest first, so it is the oldest of those it takes the goods from), with the amount of the
     * template and the lore brought up to date.
     *
     * @param template the traded item of the recipe, not modified
     * @param stock    the contents of the stock containers, may hold {@code null} and empty slots; not modified
     * @return empty if the template is not food of ours, no stock stack matches, or the stack that is handed out first
     *         has no mark (the template is then right as it is: the buyer's stack is marked fresh when picked up)
     */
    public Optional<ItemStack> resultFor(ItemStack template, ItemStack[] stock) {
        if (!api.isPerishable(template)) {
            return Optional.empty();
        }
        List<ItemStack> stacks = new ArrayList<>();
        for (ItemStack stack : stock) {
            if (stack != null && !stack.isEmpty()) {
                stacks.add(stack);
            }
        }
        return rules.oldest(template, stacks)
                .filter(oldest -> service.tagStateOf(oldest) instanceof TagState.Present)
                .map(oldest -> {
                    ItemStack result = oldest.clone();
                    result.setAmount(template.getAmount());
                    api.inspect(result, null);
                    return result;
                });
    }

    /** Whether the two stacks are the same item with our marks ignored (the amount does not matter). */
    private boolean sameItem(ItemStack template, ItemStack stock) {
        if (template.getType() != stock.getType()) {
            return false;
        }
        ItemStack a = template.clone();
        ItemStack b = stock.clone();
        stripper.strip(a);
        stripper.strip(b);
        return a.isSimilar(b);
    }

    private StockChoice.Facts factsOf(ItemStack item) {
        Optional<String> stage = api.getStage(item).map(StageInfo::id);
        boolean rotten = stage.isEmpty() && api.getProgress(item).orElse(0) >= 1000;
        OptionalLong anchor = service.tagStateOf(item) instanceof TagState.Present present
                ? OptionalLong.of(present.data().anchor()) : OptionalLong.empty();
        return new StockChoice.Facts(stage, rotten, anchor);
    }
}
