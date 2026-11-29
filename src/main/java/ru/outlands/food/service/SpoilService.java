package ru.outlands.food.service;

import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.ItemLore;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.function.Supplier;
import java.util.logging.Logger;
import net.kyori.adventure.text.Component;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import ru.outlands.food.config.FoodConfig;
import ru.outlands.food.config.model.LogLevel;
import ru.outlands.food.config.model.Profile;
import ru.outlands.food.config.model.Stage;
import ru.outlands.food.core.Ingredient;
import ru.outlands.food.core.ItemIdentity;
import ru.outlands.food.core.PdcCodec;
import ru.outlands.food.core.SpoilClock;
import ru.outlands.food.core.SpoilData;
import ru.outlands.food.core.SpoilMath;
import ru.outlands.food.core.TagState;
import ru.outlands.food.preservation.PreservationProvider;

/**
 * {@code inspect} (spec 5): marks an item, corrects its rate, finds its stage and keeps the lore line in step.
 * The decisions are made by {@link InspectPlanner}; this class only reads and writes the item.
 *
 * <p>The food components of a stage (stage 5) and the rot conversion (stage 6, needs a {@link StackSlot}) are called
 * through {@link StageHooks}.
 * {@code now} always comes from the {@link SpoilClock} of the loaded config, the only place where the debug time
 * scale is applied.
 */
public final class SpoilService {

    /** Everything derived from one loaded config; replaced as a whole on reload. */
    private record Loaded(FoodConfig config, SpoilClock clock, DisplayRenderer renderer,
                          Map<String, Entry> entries) {
    }

    private record Entry(Profile profile, Spoilable spoilable, List<Stage> stages) {
    }

    private final TagKeys keys;
    private final ItemIdentity identity;
    private final PreservationProvider preservation;
    private final StageHooks hooks;
    private final Logger logger;
    private volatile Loaded loaded;

    /**
     * Creates the service.
     *
     * @param plugin       owner of the PDC namespace
     * @param config       loaded config
     * @param identity     finds the item key of a stack
     * @param preservation rate of a place
     * @param hooks        extension points of later stages, {@link StageHooks#NONE} for none
     * @param logger       plugin logger
     */
    public SpoilService(Plugin plugin, FoodConfig config, ItemIdentity identity,
                        PreservationProvider preservation, StageHooks hooks, Logger logger) {
        this.keys = new TagKeys(plugin);
        this.identity = identity;
        this.preservation = preservation;
        this.hooks = hooks;
        this.logger = logger;
        this.loaded = load(config);
    }

    /** Switches to a freshly loaded config (reload). Curves and display texts are rebuilt. */
    public void reconfigure(FoodConfig config) {
        this.loaded = load(config);
    }

    /** The config currently in use. */
    public FoodConfig config() {
        return loaded.config();
    }

    /** The spoilage time (epoch ms, debug time scale applied) of the config currently in use. */
    public long now() {
        return loaded.clock().now();
    }

    /**
     * Looks at one item and brings it up to date.
     *
     * @param item  the stack; edited in place, so it must be the live stack of its slot (or put back by the caller)
     * @param place the inventory the item lies in, used for the preservation rate; may be {@code null}
     * @return what was done
     */
    public InspectOutcome inspect(ItemStack item, Inventory place) {
        return run(item, place).outcome();
    }

    /**
     * Like {@link #inspect(ItemStack, Inventory)}, but also does what the outcome calls for with the slot: a changed
     * stack is put back, and rotten food is replaced by rot (spec 8, through {@link StageHooks#onRotten}). If the rot
     * cannot be built the food stays, and is put back if its mark was written.
     *
     * @param slot  where the stack lies; read once, written at most once
     * @param place the inventory the item lies in (the rate of the place; overflow of a rot conversion goes here);
     *              must not be {@code null}
     * @return what was found: {@code ROTTEN} also when the food was replaced
     */
    public InspectOutcome inspect(StackSlot slot, Inventory place) {
        Objects.requireNonNull(place, "place");
        ItemStack item = slot.get();
        Inspection result = run(item, place);
        switch (result.outcome()) {
            case CHANGED -> slot.set(item);
            case ROTTEN -> {
                Optional<ItemStack> rot = hooks.onRotten(item, result.profile(), place);
                if (rot.isPresent()) {
                    debug(() -> item.getAmount() + " x " + item.getType() + " [" + result.profile().id()
                            + "] -> " + rot.get().getAmount() + " x " + rot.get().getType());
                    slot.set(rot.get());
                } else if (result.written()) {
                    slot.set(item);
                }
            }
            case IGNORED, UNCHANGED -> { }
        }
        return result.outcome();
    }

    /**
     * An item brought up to date by {@link #examine}.
     *
     * @param profile   the item's profile
     * @param spoilable curve and stage ids of the profile
     * @param data      the mark the item has now (marked and settled)
     * @param rotten    whether the food is 100% spoiled; it was NOT converted
     */
    public record Examined(Profile profile, Spoilable spoilable, SpoilData data, boolean rotten) {
    }

    /**
     * Like {@link #inspect(ItemStack, Inventory)} but tells what the item is: its profile and mark. Used by cooking,
     * which has to know the mark of the source. Edits the stack like inspect does; rot is never converted.
     *
     * @param place the inventory the item lies in; may be {@code null} for a place that is no inventory (campfire)
     * @return empty if the item has no profile or carries a mark of a newer version
     */
    public Optional<Examined> examine(ItemStack item, Inventory place) {
        Inspection result = run(item, place);
        if (result.outcome() == InspectOutcome.IGNORED) {
            return Optional.empty();
        }
        return Optional.of(new Examined(result.profile(), result.spoilable(), result.data(),
                result.outcome() == InspectOutcome.ROTTEN));
    }

    /** Curve and stage ids of the item's profile, or empty if it has none. Nothing is read from or written to the item. */
    public Optional<Spoilable> spoilableOf(ItemStack item) {
        if (item == null || item.isEmpty()) {
            return Optional.empty();
        }
        Loaded state = loaded;
        return state.config().profileFor(identity.keyOf(item)).map(p -> state.entries().get(p.id()).spoilable());
    }

    /** The spoilage rate the place requires now. */
    public double rateFor(Inventory place) {
        return preservation.rateFor(place);
    }

    /**
     * An item as a crafting ingredient (spec 9.2). Read-only: the stack is not marked. Without a profile it is
     * inedible; with a profile but no usable mark it is fresh (0).
     */
    public Ingredient ingredientOf(ItemStack item) {
        Optional<Spoilable> spoilable = spoilableOf(item);
        if (spoilable.isEmpty()) {
            return Ingredient.inedible();
        }
        TagState tags = PdcCodec.read(BukkitTags.readOnly(keys, item.getPersistentDataContainer()));
        if (tags instanceof TagState.Present present) {
            SpoilData data = present.data();
            return Ingredient.edible(SpoilMath.progressPermille(data.anchor(), data.rate(), now(),
                    spoilable.get().curve().lifetimeMs()));
        }
        return Ingredient.unmarked();
    }

    /**
     * Current progress of an item. Read-only: nothing is marked, settled or rewritten.
     *
     * @return progress in permille (an item with no usable mark is fresh, 0; rotten food has 1000 or more); empty if
     *         the item has no profile or carries a mark of a newer version that cannot be read
     */
    public OptionalInt progressOf(ItemStack item) {
        Optional<Spoilable> spoilable = spoilableOf(item);
        if (spoilable.isEmpty()) {
            return OptionalInt.empty();
        }
        TagState tags = PdcCodec.read(BukkitTags.readOnly(keys, item.getPersistentDataContainer()));
        if (tags instanceof TagState.Present present) {
            SpoilData data = present.data();
            return OptionalInt.of(SpoilMath.progressPermille(data.anchor(), data.rate(), now(),
                    spoilable.get().curve().lifetimeMs()));
        }
        return tags instanceof TagState.Unsupported ? OptionalInt.empty() : OptionalInt.of(0);
    }

    /**
     * The mark of an item as it is stored, for {@code /outlands-food info}. Read-only: nothing is marked, settled or
     * rewritten. The item is not checked against the profiles; use {@link #spoilableOf} for that.
     */
    public TagState tagStateOf(ItemStack item) {
        return PdcCodec.read(BukkitTags.readOnly(keys, item.getPersistentDataContainer()));
    }

    /** The plugin's PDC keys (for {@link StripService}). */
    TagKeys tagKeys() {
        return keys;
    }

    /** The display renderer of the config in use (for {@link StripService}). */
    DisplayRenderer renderer() {
        return loaded.renderer();
    }

    /**
     * Writes a given mark onto an item, with the lore line and food components of its stage, through the same path as
     * {@link #inspect}. Used for results of cooking and crafting. The item is edited in place.
     *
     * @param data the mark; its shown stage is ignored (it is worked out again)
     * @return {@code false} if the item has no profile or the profile is not {@code data.profile()}: nothing was done
     */
    public boolean stamp(ItemStack item, SpoilData data) {
        if (item == null || item.isEmpty()) {
            return false;
        }
        Loaded state = loaded;
        Optional<Profile> profile = state.config().profileFor(identity.keyOf(item));
        if (profile.isEmpty() || !profile.get().id().equals(data.profile())) {
            return false;
        }
        Entry entry = state.entries().get(profile.get().id());
        InspectPlan plan = InspectPlanner.plan(entry.spoilable(), new TagState.Present(data.withShownStage(null)),
                state.clock().now(), data.rate(), stage -> false);
        write(item, plan, state, entry);
        return true;
    }

    private record Inspection(InspectOutcome outcome, Profile profile, Spoilable spoilable, SpoilData data,
                              boolean written) {
        static final Inspection IGNORED = new Inspection(InspectOutcome.IGNORED, null, null, null, false);
    }

    private Inspection run(ItemStack item, Inventory place) {
        if (item == null || item.isEmpty()) {
            return Inspection.IGNORED;
        }
        Loaded state = loaded;
        Optional<Profile> profile = state.config().profileFor(identity.keyOf(item));
        if (profile.isEmpty()) {
            return Inspection.IGNORED;
        }
        Entry entry = state.entries().get(profile.get().id());
        TagState tags = PdcCodec.read(BukkitTags.readOnly(keys, item.getPersistentDataContainer()));
        InspectPlan plan = InspectPlanner.plan(entry.spoilable(), tags, state.clock().now(),
                preservation.rateFor(place), stage -> loreIsCurrent(item, state, entry, stage));
        if (plan.change() == InspectPlan.Change.SKIPPED) {
            debug(() -> "skipped " + item.getType() + ": mark of a newer version " + tags);
            return Inspection.IGNORED;
        }
        boolean written = plan.needsWrite();
        if (written) {
            write(item, plan, state, entry);
        }
        if (plan.rotten()) {
            debug(() -> item.getType() + " [" + entry.profile().id() + "] is rotten");
            return new Inspection(InspectOutcome.ROTTEN, entry.profile(), entry.spoilable(), plan.data(), written);
        }
        return new Inspection(written ? InspectOutcome.CHANGED : InspectOutcome.UNCHANGED, entry.profile(),
                entry.spoilable(), plan.data(), written);
    }

    /**
     * The stage an item's mark says is shown on it (spec 3.4 {@code shown_stage}). Read-only: nothing is marked,
     * settled or rewritten.
     *
     * @param item any stack
     * @return the stage, or empty if the item has no profile, no usable mark or an unknown stage id
     */
    public Optional<Stage> shownStage(ItemStack item) {
        if (item == null || item.isEmpty()) {
            return Optional.empty();
        }
        Loaded state = loaded;
        Optional<Profile> profile = state.config().profileFor(identity.keyOf(item));
        if (profile.isEmpty()) {
            return Optional.empty();
        }
        TagState tags = PdcCodec.read(BukkitTags.readOnly(keys, item.getPersistentDataContainer()));
        if (!(tags instanceof TagState.Present present) || present.data().shownStage() == null) {
            return Optional.empty();
        }
        return state.entries().get(profile.get().id()).stages().stream()
                .filter(stage -> stage.id().equals(present.data().shownStage()))
                .findFirst();
    }

    /**
     * Inspects every slot of an inventory and puts changed stacks back.
     *
     * @return how many stacks were changed
     */
    public int inspectInventory(Inventory inventory) {
        int changed = 0;
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            InspectOutcome outcome = inspect(StackSlot.of(inventory, slot), inventory);
            if (outcome == InspectOutcome.CHANGED || outcome == InspectOutcome.ROTTEN) {
                changed++;
            }
        }
        return changed;
    }

    private void write(ItemStack item, InspectPlan plan, Loaded state, Entry entry) {
        SpoilData data = plan.data();
        item.editPersistentDataContainer(pdc -> PdcCodec.write(BukkitTags.writable(keys, pdc), data));
        debug(() -> plan.change() + " " + item.getType() + " [" + data.profile() + "] anchor=" + data.anchor()
                + " rate=" + data.rate() + " shown=" + data.shownStage());
        if (plan.rewriteDisplay() && !plan.rotten()) {
            Stage stage = entry.stages().get(plan.stageIndex());
            List<Component> lore = state.renderer().apply(currentLore(item), stage);
            item.setData(DataComponentTypes.LORE, ItemLore.lore(lore));
            hooks.onStageDisplayed(item, entry.profile(), stage);
        }
    }

    private boolean loreIsCurrent(ItemStack item, Loaded state, Entry entry, int stageIndex) {
        return state.renderer().isCurrent(currentLore(item), entry.stages().get(stageIndex));
    }

    private static List<Component> currentLore(ItemStack item) {
        ItemLore lore = item.getData(DataComponentTypes.LORE);
        return lore == null ? List.of() : lore.lines();
    }

    private Loaded load(FoodConfig config) {
        Map<String, Entry> entries = new HashMap<>();
        for (Profile profile : config.profiles().values()) {
            entries.put(profile.id(), new Entry(profile, Spoilable.of(profile), profile.stages().stages()));
        }
        return new Loaded(config, SpoilClock.system(config.settings().timeScale()), DisplayRenderer.of(config),
                Map.copyOf(entries));
    }

    private void debug(Supplier<String> message) {
        if (loaded.config().settings().logLevel() == LogLevel.DEBUG) {
            logger.info("[debug] " + message.get());
        }
    }
}
