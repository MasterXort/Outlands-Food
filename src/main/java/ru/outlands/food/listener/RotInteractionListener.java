package ru.outlands.food.listener;

import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Effect;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.data.Levelled;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import ru.outlands.food.config.FoodConfig;
import ru.outlands.food.config.model.RotGroup;
import ru.outlands.food.core.CompostStep;
import ru.outlands.food.core.ItemIdentity;
import ru.outlands.food.core.RotAction;
import ru.outlands.food.service.HandExchange;
import ru.outlands.food.service.ItemKeyFactory;
import ru.outlands.food.service.RotIndex;
import ru.outlands.food.service.SpoilService;

/**
 * Right click with a rot item (spec 8): {@code empty_into} (rot bowl -> bowl) and putting it into a composter.
 *
 * <p>Which of the two happens is {@link RotAction#choose}; this class only reads the click and moves items. A click
 * whose item use was denied earlier (the food in hand has just turned into rot, see {@link ConsumeListener}) is left
 * alone, so a fresh rot item does not act on the click that created it.
 *
 * <p>[VERIFY on a server] the composter effect, the level change through {@link Levelled}, and that cancelling the
 * click stops the vanilla composter from also taking the item.
 */
public final class RotInteractionListener implements Listener {

    /** The vanilla composter becomes ready one second after level 7; we jump straight to this level instead. */
    private static final int READY_LEVEL = 8;

    private final SpoilService service;
    private final ItemIdentity identity;
    private final ItemKeyFactory factory;
    private FoodConfig indexedConfig;
    private RotIndex index;

    /** Creates the listener. */
    public RotInteractionListener(SpoilService service, ItemIdentity identity, ItemKeyFactory factory) {
        this.service = service;
        this.identity = identity;
        this.factory = factory;
    }

    /** Empties a rot item or puts it into a composter. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent event) {
        EquipmentSlot hand = event.getHand();
        if (hand == null || event.useItemInHand() == Event.Result.DENY || !isRightClick(event.getAction())) {
            return;
        }
        ItemStack held = event.getItem();
        if (held == null || held.isEmpty()) {
            return;
        }
        Optional<RotGroup> found = groupOf(held);
        if (found.isEmpty()) {
            return;
        }
        RotGroup group = found.get();
        Player player = event.getPlayer();
        Block block = event.getClickedBlock();
        boolean onComposter = block != null && block.getType() == Material.COMPOSTER;
        if (!onComposter && block != null && block.getType().isInteractable() && !player.isSneaking()) {
            return; // the block (a chest, a door...) takes the click
        }
        switch (RotAction.choose(onComposter, group.compostable(), group.emptyInto().isPresent())) {
            case EMPTY -> empty(event, group, player, hand);
            case COMPOST -> compost(event, group, player, hand, block);
            case NONE -> { }
        }
    }

    private void empty(PlayerInteractEvent event, RotGroup group, Player player, EquipmentSlot hand) {
        Optional<ItemStack> given = factory.create(group.emptyInto().orElseThrow());
        if (given.isEmpty()) {
            return; // cannot build the item (Nexo item before the Nexo stage): nothing is taken
        }
        deny(event);
        HandExchange.takeOne(player, hand, given);
    }

    private void compost(PlayerInteractEvent event, RotGroup group, Player player, EquipmentSlot hand, Block block) {
        if (!(block.getBlockData() instanceof Levelled composter)) {
            return;
        }
        CompostStep step = CompostStep.apply(composter.getLevel(), group.compostChance(),
                ThreadLocalRandom.current().nextDouble());
        if (!step.consumed()) {
            return; // full: the game does what it always does (e.g. hands out the bone meal)
        }
        deny(event);
        if (step.raised()) {
            composter.setLevel(step.newLevel() == CompostStep.LAST_ACCEPTING_LEVEL + 1 ? READY_LEVEL : step.newLevel());
            block.setBlockData(composter);
        }
        block.getWorld().playEffect(block.getLocation(), Effect.COMPOSTER_FILL_ATTEMPT, step.raised());
        HandExchange.takeOne(player, hand, group.emptyInto().flatMap(factory::create));
    }

    private static void deny(PlayerInteractEvent event) {
        event.setUseItemInHand(Event.Result.DENY);
        event.setUseInteractedBlock(Event.Result.DENY);
    }

    private static boolean isRightClick(Action action) {
        return action == Action.RIGHT_CLICK_AIR || action == Action.RIGHT_CLICK_BLOCK;
    }

    /** The group of a rot item; the index is rebuilt when the config was reloaded. */
    private Optional<RotGroup> groupOf(ItemStack item) {
        FoodConfig config = service.config();
        if (config != indexedConfig) {
            index = RotIndex.of(config);
            indexedConfig = config;
        }
        return index.groupOf(identity.keyOf(item));
    }
}
