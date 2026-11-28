package ru.outlands.food.listener;

import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import ru.outlands.food.service.InspectOutcome;
import ru.outlands.food.service.SpoilService;
import ru.outlands.food.service.StackSlot;

/**
 * Eating (spec 5.1, 7.2).
 *
 * <ul>
 *   <li>Right click with food: the stack in hand is inspected <em>before</em> the use starts, so its components
 *       already match its stage when the game reads them. This is what normally makes the eaten values current.
 *   <li>{@link PlayerItemConsumeEvent}: the eaten stack is inspected once more. Rotten food is not eaten and turns
 *       into rot (stage 6). If the stage moved during the eating animation, the refreshed copy replaces the item
 *       of the event.
 * </ul>
 *
 * <p>[VERIFY on a server] that components written onto the event's item are the ones the game applies, and what
 * happens to the stack in hand after {@code setItem}: see {@code HANDOFF-food.md}.
 */
public final class ConsumeListener implements Listener {

    private final SpoilService service;

    /** Creates the listener. */
    public ConsumeListener(SpoilService service) {
        this.service = service;
    }

    /** Brings the stack in hand up to date before the game starts using it. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onUse(PlayerInteractEvent event) {
        if (event.getAction() == Action.PHYSICAL || event.getHand() == null) {
            return;
        }
        PlayerInventory inventory = event.getPlayer().getInventory();
        InspectOutcome outcome = service.inspect(StackSlot.hand(inventory, event.getHand()), inventory);
        if (outcome == InspectOutcome.ROTTEN && isRightClick(event.getAction())) {
            // The food in hand was just swapped for rot (or cannot be): it must not be used, and the rot item must not
            // act on this same click (RotInteractionListener skips a click whose item use is denied).
            event.setUseItemInHand(Event.Result.DENY);
        }
    }

    /**
     * Inspects the eaten stack: rotten food is not eaten. The event's item is only a copy, so the rot replaces the
     * <em>live</em> stack in the eating hand, not through {@code setItem} of the event (whether the stack shrinks after
     * that is unverified). A refreshed stage replaces the event's item.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onConsume(PlayerItemConsumeEvent event) {
        Player player = event.getPlayer();
        ItemStack eaten = event.getItem();
        switch (service.inspect(eaten, player.getInventory())) {
            case ROTTEN -> {
                event.setCancelled(true);
                service.inspect(StackSlot.hand(player.getInventory(), event.getHand()), player.getInventory());
            }
            case CHANGED -> event.setItem(eaten);
            case IGNORED, UNCHANGED -> { }
        }
    }

    private static boolean isRightClick(Action action) {
        return action == Action.RIGHT_CLICK_AIR || action == Action.RIGHT_CLICK_BLOCK;
    }
}
