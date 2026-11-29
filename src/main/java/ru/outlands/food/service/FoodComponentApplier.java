package ru.outlands.food.service;

import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.Consumable;
import io.papermc.paper.datacomponent.item.FoodProperties;
import io.papermc.paper.datacomponent.item.consumable.ConsumeEffect;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.logging.Logger;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import ru.outlands.food.config.BukkitEffectTypeChecker;
import ru.outlands.food.config.model.Stage;
import ru.outlands.food.config.model.StageEffect;
import ru.outlands.food.core.EffectGroup;
import ru.outlands.food.core.FoodMath;

/**
 * Writes the {@code food} and {@code consumable} components of a spoilage stage onto an item (spec 7.1), so the
 * game itself applies the right nutrition, saturation and effects when the item is eaten.
 *
 * <p>This is the only class that touches Paper's (experimental) Data Component API for food. Base values always
 * come from the <em>prototype</em> of the item, never from the stack in hand, so repeated writes never compound
 * and {@link #apply} is idempotent. Stage effects are appended to the prototype's own consume effects
 * (raw chicken keeps its hunger chance).
 */
public final class FoodComponentApplier {

    /**
     * The prototype's food components.
     *
     * @param food       {@code food} of the prototype; {@code null} if the item is not food on its own (a cake item)
     * @param consumable {@code consumable} of the prototype; {@code null} if there is none
     */
    public record Base(FoodProperties food, Consumable consumable) {
    }

    private final Function<ItemStack, Base> prototypes;
    private final Logger logger;

    /**
     * Creates the applier.
     *
     * @param prototypes finds the prototype components of a stack; {@link #vanillaPrototypes()} for vanilla items
     *                   (the Nexo prototype is plugged in at the Nexo stage)
     * @param logger     plugin logger
     */
    public FoodComponentApplier(Function<ItemStack, Base> prototypes, Logger logger) {
        this.prototypes = prototypes;
        this.logger = logger;
    }

    /**
     * Prototype lookup for vanilla items: the default components of the item's material.
     *
     * @return the lookup
     */
    public static Function<ItemStack, Base> vanillaPrototypes() {
        return item -> {
            Material material = item.getType();
            return new Base(material.getDefaultData(DataComponentTypes.FOOD),
                    material.getDefaultData(DataComponentTypes.CONSUMABLE));
        };
    }

    /**
     * Prototype components of an item.
     *
     * @param item any stack of the item
     * @return the prototype's {@code food} and {@code consumable}
     */
    public Base baseOf(ItemStack item) {
        return prototypes.apply(item);
    }

    /**
     * Makes the item's components match a stage. Safe to call again with the same stage. An item whose prototype
     * has no {@code food} component is left alone: there is no base nutrition to scale and none is invented.
     *
     * @param item  the stack, edited in place
     * @param stage the stage to apply
     */
    public void apply(ItemStack item, Stage stage) {
        Base base = prototypes.apply(item);
        if (base.food() == null) {
            return;
        }
        item.setData(DataComponentTypes.FOOD, FoodProperties.food()
                .nutrition(FoodMath.nutrition(base.food().nutrition(), stage.foodMultiplier()))
                .saturation(FoodMath.saturation(base.food().saturation(), stage.saturationMultiplier()))
                .canAlwaysEat(base.food().canAlwaysEat()));
        applyEffects(item, base.consumable(), stage);
    }

    /**
     * Puts the prototype's {@code food} and {@code consumable} back, undoing every {@link #apply}. An item whose
     * prototype has no {@code food} is left alone (nothing was ever written onto it).
     *
     * @param item the stack, edited in place
     */
    public void restore(ItemStack item) {
        Base base = prototypes.apply(item);
        if (base.food() == null) {
            return;
        }
        item.setData(DataComponentTypes.FOOD, base.food());
        restorePrototype(item, base.consumable());
    }

    private void applyEffects(ItemStack item, Consumable prototype, Stage stage) {
        List<ConsumeEffect> extra = stageEffects(stage);
        if (extra.isEmpty() || prototype == null) {
            if (!extra.isEmpty()) {
                logger.warning(item.getType() + " has no consumable component: effects of stage '" + stage.id()
                        + "' cannot be applied");
            }
            restorePrototype(item, prototype);
            return;
        }
        List<ConsumeEffect> all = new ArrayList<>(prototype.consumeEffects());
        all.addAll(extra);
        item.setData(DataComponentTypes.CONSUMABLE, Consumable.consumable()
                .consumeSeconds(prototype.consumeSeconds())
                .animation(prototype.animation())
                .sound(prototype.sound())
                .hasConsumeParticles(prototype.hasConsumeParticles())
                .effects(all));
    }

    /**
     * Puts the prototype's {@code consumable} back. Not {@code resetData}: that returns to the base material's
     * default, which is wrong for a Nexo item with its own {@code consumable}. For a vanilla item the value equals
     * the default, so the game drops it from the item's patch again.
     */
    private static void restorePrototype(ItemStack item, Consumable prototype) {
        if (prototype == null) {
            item.resetData(DataComponentTypes.CONSUMABLE);
        } else {
            item.setData(DataComponentTypes.CONSUMABLE, prototype);
        }
    }

    private List<ConsumeEffect> stageEffects(Stage stage) {
        List<ConsumeEffect> result = new ArrayList<>();
        for (EffectGroup group : FoodMath.groupByProbability(stage.effects())) {
            List<PotionEffect> effects = new ArrayList<>();
            for (StageEffect effect : group.effects()) {
                PotionEffectType type = BukkitEffectTypeChecker.find(effect.type());
                if (type == null) {
                    // the loader rejects unknown types, so this means the registry changed under a loaded config
                    logger.warning("stage '" + stage.id() + "': unknown effect type '" + effect.type() + "' skipped");
                    continue;
                }
                effects.add(new PotionEffect(type, FoodMath.durationTicks(effect.duration()), effect.amplifier()));
            }
            if (!effects.isEmpty()) {
                result.add(ConsumeEffect.applyStatusEffects(effects, (float) group.probability()));
            }
        }
        return result;
    }
}
