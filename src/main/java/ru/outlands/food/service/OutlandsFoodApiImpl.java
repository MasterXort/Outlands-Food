package ru.outlands.food.service;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import ru.outlands.food.api.InspectResult;
import ru.outlands.food.api.OutlandsFoodApi;
import ru.outlands.food.api.StageInfo;
import ru.outlands.food.core.CookPlanner;
import ru.outlands.food.core.CraftPlanner;
import ru.outlands.food.core.Ingredient;
import ru.outlands.food.core.SpoilData;
import ru.outlands.food.core.SpoilMath;
import ru.outlands.food.service.SpoilService.Examined;

/**
 * The implementation behind {@link OutlandsFoodApi}. It is registered with Bukkit's services manager; other plugins
 * see only the interface, so nothing in this class or its neighbours is part of the public API.
 *
 * <p>Thin glue over {@link SpoilService}, {@link CookPlanner}, {@link CraftPlanner} and {@link StripService}: every
 * decision is made in those. The rate of every mark written here is {@code rateFor(null)}, the rate of no particular
 * place.
 */
public final class OutlandsFoodApiImpl implements OutlandsFoodApi {

    private final SpoilService service;
    private final StripService stripper;

    /** Creates the API over the plugin's services. */
    public OutlandsFoodApiImpl(SpoilService service, StripService stripper) {
        this.service = service;
        this.stripper = stripper;
    }

    @Override
    public boolean isPerishable(ItemStack item) {
        return service.spoilableOf(item).isPresent();
    }

    @Override
    public OptionalInt getProgress(ItemStack item) {
        return service.progressOf(item);
    }

    @Override
    public Optional<StageInfo> getStage(ItemStack item) {
        Optional<Spoilable> spoilable = service.spoilableOf(item);
        OptionalInt progress = service.progressOf(item);
        if (spoilable.isEmpty() || progress.isEmpty()) {
            return Optional.empty();
        }
        return StageLookup.at(spoilable.get(), progress.getAsInt());
    }

    @Override
    public boolean setProgress(ItemStack item, int permille) {
        if (permille < 0 || permille > 1000) {
            throw new IllegalArgumentException("progress must be in 0..1000 permille, got " + permille);
        }
        Optional<Spoilable> spoilable = service.spoilableOf(item);
        if (spoilable.isEmpty()) {
            return false;
        }
        double rate = service.rateFor(null);
        long anchor = SpoilMath.anchorForProgress(service.now(), rate, permille, spoilable.get().curve());
        return service.stamp(item, new SpoilData(spoilable.get().profileId(), anchor, rate, null));
    }

    @Override
    public InspectResult inspect(ItemStack item, Inventory place) {
        return switch (service.inspect(item, place)) {
            case IGNORED -> InspectResult.IGNORED;
            case UNCHANGED -> InspectResult.UNCHANGED;
            case CHANGED -> InspectResult.CHANGED;
            case ROTTEN -> InspectResult.ROTTEN;
        };
    }

    @Override
    public int averageProgress(List<ItemStack> ingredients) {
        return SpoilMath.averageProgressPermille(ingredientsOf(ingredients));
    }

    @Override
    public boolean applyCookRollback(ItemStack source, ItemStack result) {
        Optional<Spoilable> target = service.spoilableOf(result);
        if (target.isEmpty()) {
            return false;
        }
        Optional<Examined> examined = service.examine(source, null);
        if (examined.isEmpty()) {
            return false;
        }
        Optional<SpoilData> planned = CookPlanner.plan(examined.get().data(), examined.get().spoilable().curve(),
                target.get().profileId(), target.get().curve(), service.now(), service.rateFor(null));
        return planned.isPresent() && service.stamp(result, planned.get());
    }

    @Override
    public boolean averageWithRollback(List<ItemStack> ingredients, ItemStack result) {
        Optional<Spoilable> target = service.spoilableOf(result);
        if (target.isEmpty()) {
            return false;
        }
        Optional<SpoilData> planned = CraftPlanner.planWithRollback(ingredientsOf(ingredients),
                target.get().profileId(), target.get().curve(), service.now(), service.rateFor(null));
        return planned.isPresent() && service.stamp(result, planned.get());
    }

    @Override
    public boolean strip(ItemStack item) {
        return stripper.strip(item);
    }

    private List<Ingredient> ingredientsOf(List<ItemStack> stacks) {
        Objects.requireNonNull(stacks, "ingredients");
        return stacks.stream().map(service::ingredientOf).toList();
    }
}
