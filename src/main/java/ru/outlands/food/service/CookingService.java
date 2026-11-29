package ru.outlands.food.service;

import java.util.Optional;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import ru.outlands.food.core.CookPlanner;
import ru.outlands.food.core.MergeToOlder;
import ru.outlands.food.core.SpoilData;
import ru.outlands.food.service.SpoilService.Examined;

/**
 * Cooking (spec 9.1): the result of a furnace, smoker, blast furnace or campfire gets the source's mark rolled back by
 * one stage. The decisions are made by {@link CookPlanner} and {@link MergeToOlder}; this class reads and writes items.
 */
public final class CookingService {

    /**
     * What to do with a cooking event.
     *
     * @param result    the result stack to set (edited in place; the same object that was passed in, or the rot item)
     * @param cancelled whether the event has to be cancelled (the source is rotten and no rot item can be built)
     */
    public record Outcome(ItemStack result, boolean cancelled) {
    }

    private final SpoilService service;
    private final RotService rot;

    /** Creates the service. */
    public CookingService(SpoilService service, RotService rot) {
        this.service = service;
        this.rot = rot;
    }

    /**
     * Works out the result of one cooked item.
     *
     * <p>An unmarked source is marked first (fresh). A result without a profile (dried kelp) is returned as it is. A
     * rotten source gives one rot item of its group instead of a result (spec 5 step 5). If the output slot holds
     * the same profile, the older of the two marks is stored on both (the slot's stack is edited in place).
     *
     * @param source the cooked item; marked in place
     * @param result the vanilla result (a copy)
     * @param place  the furnace's inventory, {@code null} for a campfire
     * @param output the live stack of the output slot, {@code null} if there is none or it is empty
     * @return what to put into the event
     */
    public Outcome cook(ItemStack source, ItemStack result, Inventory place, ItemStack output) {
        Optional<Examined> examined = service.examine(source, place);
        Optional<Spoilable> target = service.spoilableOf(result);
        if (examined.isEmpty() || target.isEmpty()) {
            return new Outcome(result, false);
        }
        long now = service.now();
        Optional<SpoilData> planned = CookPlanner.plan(examined.get().data(), examined.get().spoilable().curve(),
                target.get().profileId(), target.get().curve(), now, service.rateFor(place));
        if (planned.isEmpty()) {
            return rotInstead(source, examined.get(), place);
        }
        SpoilData data = mergeWithOutput(planned.get(), place, output, now);
        service.stamp(result, data);
        return new Outcome(result, false);
    }

    private Outcome rotInstead(ItemStack source, Examined examined, Inventory place) {
        ItemStack one = source.clone();
        one.setAmount(1);
        return rot.convert(one, examined.profile(), place)
                .map(item -> new Outcome(item, false))
                .orElseGet(() -> new Outcome(null, true));
    }

    private SpoilData mergeWithOutput(SpoilData result, Inventory place, ItemStack output, long now) {
        if (output == null || output.isEmpty()) {
            return result;
        }
        Optional<Examined> slot = service.examine(output, place);
        if (slot.isEmpty() || !slot.get().data().profile().equals(result.profile())) {
            return result;
        }
        SpoilData older = MergeToOlder.choose(slot.get().data(), result, now);
        if (older != slot.get().data()) {
            service.stamp(output, older);
        }
        return older;
    }
}
