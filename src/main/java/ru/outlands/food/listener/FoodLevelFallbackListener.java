package ru.outlands.food.listener;

import java.util.Optional;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import ru.outlands.food.config.model.Stage;
import ru.outlands.food.core.FoodMath;
import ru.outlands.food.service.FoodComponentApplier;
import ru.outlands.food.service.SpoilService;

/**
 * Fallback for spec 7.2: if the game turns out NOT to apply the components written onto the eaten item, this sets
 * the nutrition and saturation of the item's stage by hand when the player eats it.
 *
 * <p>Off by default; the plugin registers it only when the switch in {@code OutlandsFoodPlugin} is on. It sets
 * absolute values (food level before + nutrition of the stage), so it gives the same result when the components
 * were applied already. Effects are not handled here: they only work through the consumable component.
 *
 * <p>[VERIFY on a server] whether this is needed at all.
 */
public final class FoodLevelFallbackListener implements Listener {

    private static final int MAX_FOOD_LEVEL = 20;

    private final Plugin plugin;
    private final SpoilService service;
    private final FoodComponentApplier applier;

    /** Creates the listener. */
    public FoodLevelFallbackListener(Plugin plugin, SpoilService service, FoodComponentApplier applier) {
        this.plugin = plugin;
        this.service = service;
        this.applier = applier;
    }

    /** Corrects the food level of a player who ate a spoiling item. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onFoodLevel(FoodLevelChangeEvent event) {
        ItemStack item = event.getItem();
        if (item == null || !(event.getEntity() instanceof Player player)) {
            return;
        }
        Optional<Stage> stage = service.shownStage(item);
        var food = applier.baseOf(item).food();
        if (stage.isEmpty() || food == null) {
            return;
        }
        int nutrition = FoodMath.nutrition(food.nutrition(), stage.get().foodMultiplier());
        float saturation = FoodMath.saturation(food.saturation(), stage.get().saturationMultiplier());
        float saturationBefore = player.getSaturation();
        event.setFoodLevel(Math.min(MAX_FOOD_LEVEL, player.getFoodLevel() + nutrition));
        // the game raises saturation after this event: correct it on the next tick (capped by the food level)
        plugin.getServer().getScheduler().runTask(plugin, () -> player.setSaturation(
                Math.min(saturationBefore + saturation, player.getFoodLevel())));
    }
}
