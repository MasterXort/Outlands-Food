package ru.outlands.food.config;

import java.util.function.Predicate;
import ru.outlands.food.config.model.ItemKey;

/**
 * Item key checker with Nexo support (spec 11.3). Vanilla keys go to the delegate. Nexo keys are
 * {@link ItemExistence#UNKNOWN} until {@link #markLoaded()} (called on {@code NexoItemsLoadedEvent}); after that the
 * Nexo item registry is asked on every check, so a repeat of the event ({@code /nexo reload}) sees the new item set.
 *
 * <p>No Nexo class is used here: the registry is passed in as a predicate, which keeps this class testable and safe
 * to load on a server without Nexo.
 */
public final class NexoAwareItemKeyChecker implements ItemKeyChecker {

    private final ItemKeyChecker vanilla;
    private final Predicate<String> nexoExists;
    private volatile boolean loaded;

    /**
     * Creates the checker.
     *
     * @param vanilla    decides vanilla keys
     * @param nexoExists whether a Nexo item id exists right now; only called after {@link #markLoaded()}
     */
    public NexoAwareItemKeyChecker(ItemKeyChecker vanilla, Predicate<String> nexoExists) {
        this.vanilla = vanilla;
        this.nexoExists = nexoExists;
    }

    /** Declares that Nexo has loaded its items: from now on Nexo keys get a real answer. */
    public void markLoaded() {
        loaded = true;
    }

    @Override
    public ItemExistence check(ItemKey key) {
        if (key.namespace() != ItemKey.Namespace.NEXO) {
            return vanilla.check(key);
        }
        if (!loaded) {
            return ItemExistence.UNKNOWN;
        }
        return nexoExists.test(key.id()) ? ItemExistence.EXISTS : ItemExistence.MISSING;
    }
}
