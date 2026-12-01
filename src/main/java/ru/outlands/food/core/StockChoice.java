package ru.outlands.food.core;

import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * The rules by which a player shop picks its stock (stock of food in a chest): which stacks count as stock for a
 * template, in which order they are handed out, and which stack decides the freshness mark of what the buyer gets.
 *
 * <p>Pure logic over any stack type {@code S}, so it is tested without a server. The Bukkit side
 * ({@code FoodStockPolicy}) supplies the two readers: whether two stacks are the same item once our marks are
 * ignored, and what the stack's mark says.
 *
 * @param <S> the stack type
 */
public final class StockChoice<S> {

    /** Order value of a stack whose age is unknown (no mark, or a mark of a newer version): handed out last. */
    public static final long LATEST = Long.MAX_VALUE;

    /**
     * What the rules need to know about one stack.
     *
     * @param stageId the stage the stack is in by its anchor; empty if it has none (not food of ours, an unreadable
     *                mark, or already rotten)
     * @param rotten  whether the food is 100% spoiled and not yet turned into rot
     * @param anchor  the anchor of its mark (epoch ms; a smaller value is older food); empty without a readable mark
     */
    public record Facts(Optional<String> stageId, boolean rotten, OptionalLong anchor) {
    }

    private final BiPredicate<S, S> sameItem;
    private final Function<S, Facts> facts;
    private final Supplier<Set<String>> refusedStages;

    /**
     * Creates the rules.
     *
     * @param sameItem      whether the stock is the same item as the template, ignoring our mark and our lore line
     *                      (the amount is ignored too)
     * @param facts         reads the mark of a stack; read-only
     * @param refusedStages ids of the refused stages now in the config ({@code shopkeepers.refuse_stages}), read on
     *                      every call because a reload changes them
     */
    public StockChoice(BiPredicate<S, S> sameItem, Function<S, Facts> facts, Supplier<Set<String>> refusedStages) {
        this.sameItem = sameItem;
        this.facts = facts;
        this.refusedStages = refusedStages;
    }

    /**
     * The reason a shop must not take or hand out this food: its stage id, or {@code rot} for 100% spoiled food.
     *
     * @return empty if the stack is not refused
     */
    public Optional<String> refusal(S stack) {
        Facts f = facts.apply(stack);
        return TradeStagePolicy.refuses(refusedStages.get(), f.stageId(), f.rotten())
                ? Optional.of(f.stageId().orElse("rot")) : Optional.empty();
    }

    /** Whether {@code stock} counts as stock for {@code template}: the same item, and not of a refused stage. */
    public boolean matches(S template, S stock) {
        return sameItem.test(template, stock) && refusal(stock).isEmpty();
    }

    /**
     * Position of a stack in the order of hand-out: its anchor, so older food (smaller anchor) goes first. A stack
     * without a readable mark counts as the freshest.
     */
    public long order(S stock) {
        return facts.apply(stock).anchor().orElse(LATEST);
    }

    /**
     * The stock stack that decides the mark of what the buyer gets: the oldest of the matching stacks. The shop hands
     * out the matching stacks oldest first, so this is the oldest stack of those it takes the goods from.
     *
     * @param template the traded item
     * @param stock    the non-empty stacks of the stock containers in container order; not modified
     * @return the matching stack with the smallest order (the first one on a tie, like the slot order of the shop);
     *         empty if none matches
     */
    public Optional<S> oldest(S template, List<? extends S> stock) {
        S best = null;
        long bestOrder = 0;
        for (S candidate : stock) {
            if (!matches(template, candidate)) {
                continue;
            }
            long order = order(candidate);
            if (best == null || order < bestOrder) {
                best = candidate;
                bestOrder = order;
            }
        }
        return Optional.ofNullable(best);
    }
}
