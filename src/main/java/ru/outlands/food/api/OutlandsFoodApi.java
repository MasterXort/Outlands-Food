package ru.outlands.food.api;

import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

/**
 * Public Java API of Outlands-Food: the one point of integration for other plugins (spec 13.2), for example a
 * cooking station that has to give its result the right freshness.
 *
 * <h2>Getting the API</h2>
 * <pre>{@code
 * RegisteredServiceProvider<OutlandsFoodApi> provider =
 *         getServer().getServicesManager().getRegistration(OutlandsFoodApi.class);
 * if (provider != null) {
 *     OutlandsFoodApi food = provider.getProvider();
 * }
 * }</pre>
 * The service is registered when Outlands-Food enables and stays valid across {@code /outlands-food reload}.
 * Declare {@code softdepend: [Outlands-Food]} (or {@code depend}) in your {@code plugin.yml} so the service exists
 * when your plugin enables.
 *
 * <h2>Rules that hold for every method</h2>
 * <ul>
 *   <li><b>Main thread only.</b> The methods read and write item data and must not be called from other threads.</li>
 *   <li><b>Progress</b> is an {@code int} in <b>permille</b> of the item's lifetime: {@code 0} is fresh, {@code 500}
 *       is half way, {@code 1000} and above is rotten (8.3% is {@code 83}). Stage thresholds use the same unit.</li>
 *   <li><b>Items are edited in place.</b> Methods that change an item change the stack that was passed in and
 *       return what happened; they never return a copy. The stack must be the live stack of its slot, or the
 *       caller puts it back (the same contract as Bukkit's {@code ItemStack} setters on a mirror of a slot).
 *       Methods documented as read-only never modify any stack.</li>
 *   <li><b>Not food is not an error.</b> A {@code null} or empty stack, or an item without a profile, makes
 *       queries return {@code false} / an empty {@code Optional} and mutators return {@code false}: nothing is
 *       touched and nothing is thrown. Only an invalid argument value throws
 *       {@link IllegalArgumentException}.</li>
 *   <li><b>Rate.</b> New marks get the spoilage rate of "no particular place" (1.0 today). A stack that lies in a
 *       place with another rate is corrected by the plugin at its next inspection, without changing its age.</li>
 *   <li><b>Rounding.</b> The age of every mark that is written is rounded to the profile's batch, always towards
 *       <em>older</em> food: a stack never gets fresher than requested, but may be up to one batch older.</li>
 * </ul>
 */
public interface OutlandsFoodApi {

    /**
     * Whether the item spoils: it has a spoilage profile (spec 4). Read-only.
     *
     * <p>Rotten food and food with an unreadable mark are still perishable. A Nexo item without a profile is not,
     * even if its base material is food.
     *
     * @param item any stack, may be {@code null}
     * @return {@code true} if the item has a profile
     */
    boolean isPerishable(ItemStack item);

    /**
     * Current spoilage of the item. Read-only: the item is not marked, settled or rewritten.
     *
     * <p>Food that has no mark yet counts as fresh ({@code 0}); it is marked at its first inspection. Rotten food
     * that was not converted yet has {@code 1000} or more.
     *
     * @param item any stack, may be {@code null}
     * @return progress in permille; empty if the item is not perishable or carries a mark written by a newer
     *         version of the plugin (it cannot be read)
     */
    OptionalInt getProgress(ItemStack item);

    /**
     * Current stage of the item, worked out from its progress. Read-only, like {@link #getProgress}.
     *
     * @param item any stack, may be {@code null}
     * @return the stage; empty if the item is not perishable, its mark cannot be read, or it is already rotten
     *         (progress 1000 or more: rot has no stage)
     */
    Optional<StageInfo> getStage(ItemStack item);

    /**
     * Gives the item an exact spoilage, as if it had been spoiling for that share of its lifetime. The mark, the
     * stage line in the lore and the food components are written in place.
     *
     * <p>The value {@code 1000} writes a fully spoiled mark; the stack is converted into rot by the plugin at its
     * next inspection, not by this call. An existing mark is overwritten, including one of a newer plugin version.
     * See the rounding rule in the class description.
     *
     * @param item     the stack to change, edited in place
     * @param permille progress, 0..1000
     * @return {@code true} if the mark was written; {@code false} if the item is not perishable (nothing done)
     * @throws IllegalArgumentException if {@code permille} is outside 0..1000
     */
    boolean setProgress(ItemStack item, int permille);

    /**
     * Brings an item up to date, exactly as the plugin does on pickup or inventory click: marks it if it has no
     * mark, corrects its rate for the place, finds its stage and rewrites the lore line and food components if the
     * stage changed. The stack is edited in place.
     *
     * <p>Rotten food is <b>not</b> converted into rot here (there is no slot to put the rot into); the call only
     * reports {@link InspectResult#ROTTEN}.
     *
     * @param item  the stack, edited in place
     * @param place the inventory the stack lies in, used for the spoilage rate of the place; {@code null} if it lies
     *              in no inventory
     * @return what was found and done
     */
    InspectResult inspect(ItemStack item, Inventory place);

    /**
     * Average progress of the perishable items (spec 9.2), the rule used for crafting. Read-only: nothing is marked.
     *
     * <p>Stacks that are {@code null}, empty or not perishable are ignored; each remaining stack counts once,
     * whatever its amount. A perishable stack without a mark counts as fresh ({@code 0}); a rotten one counts with
     * its real progress (1000 or more). The result is rounded down.
     *
     * @param ingredients the stacks, not modified
     * @return the average in permille; {@code 0} if no stack is perishable (the result of such a craft is fresh)
     */
    int averageProgress(List<ItemStack> ingredients);

    /**
     * Cooking by rollback (spec 9.1): the result gets the source's spoilage rolled back by one stage, keeping its
     * relative position inside the stage (mapped by stage number, so profiles with different lifetimes work). A
     * source in its first stage is not rolled back. The rate of the result is the rate of no particular place.
     *
     * <p>A source without a mark is marked first (fresh) and written in place, as a furnace does. The result gets
     * the mark, lore line and food components in place; its amount is not changed. The furnace output merge and the
     * rot conversion of a rotten source are not part of this call.
     *
     * @param source the cooked item; marked in place if it had no mark
     * @param result the cooking product, edited in place
     * @return {@code true} if the result was marked; {@code false} (result untouched) if the source or the result is
     *         not perishable, or the source is already rotten
     */
    boolean applyCookRollback(ItemStack source, ItemStack result);

    /**
     * Average of several ingredients followed by the one-stage rollback: for stations that heat many ingredients at
     * once (spec 9.3). Use {@link #averageProgress} alone for a station that does not heat.
     *
     * <p>The ingredients may have different profiles, so the average is read as a share of the <em>result's</em>
     * lifetime and its stage and position inside the stage come from the result's own stage thresholds. The result
     * gets the mark, lore line and food components in place. Ingredients are not modified.
     *
     * @param ingredients the stacks, not modified; the rules of {@link #averageProgress} apply
     * @param result      the product, edited in place
     * @return {@code true} if the result was marked; {@code false} (result untouched) if the result is not
     *         perishable or the average is already 1000 or more
     */
    boolean averageWithRollback(List<ItemStack> ingredients, ItemStack result);

    /**
     * Removes everything this plugin added to the item: its mark, its stage line in the lore, and the food
     * components of the stage (they go back to the item's prototype: the vanilla default, or the Nexo item's own).
     * The lore the item has by itself is kept. Meant for "clean" templates, for example shop items.
     *
     * <p>The plugin marks perishable food again at the next inspection, so strip a stack that does not lie in a
     * watched inventory (a template that lives in a shop editor or a config).
     *
     * @param item the stack, edited in place
     * @return {@code true} if something was removed; {@code false} if the item carried nothing of ours
     */
    boolean strip(ItemStack item);
}
