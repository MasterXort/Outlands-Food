package ru.outlands.food.core;

import java.util.List;
import ru.outlands.food.config.model.StageEffect;

/**
 * Stage effects that share one chance. The game's {@code apply_effects} consume effect carries a single probability
 * for its whole list, so effects with different chances need separate groups.
 *
 * @param probability chance 0.0..1.0 (above 0) that the whole group is applied
 * @param effects     effects of the group, in config order
 */
public record EffectGroup(double probability, List<StageEffect> effects) {

    /** Copies the effect list. */
    public EffectGroup {
        effects = List.copyOf(effects);
    }
}
