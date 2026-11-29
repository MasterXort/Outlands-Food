package ru.outlands.food.command;

import java.util.Optional;
import java.util.function.Supplier;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import ru.outlands.food.api.OutlandsFoodApi;
import ru.outlands.food.api.StageInfo;
import ru.outlands.food.config.PercentParser;
import ru.outlands.food.config.model.Profile;
import ru.outlands.food.service.SpoilService;
import ru.outlands.food.service.Spoilable;
import ru.outlands.food.service.StripService;

/**
 * What the four subcommands do. Thin Bukkit code: it reads the held item, calls the decision classes of this package
 * and the services, and sends the texts of {@code messages.yml}.
 *
 * <p>{@code set} goes through the public {@link OutlandsFoodApi} so it behaves exactly like another plugin that sets
 * spoilage; {@code info} reads the mark through {@link SpoilService} because rate and anchor are not part of the API.
 */
final class CommandActions {

    private final SpoilService service;
    private final OutlandsFoodApi api;
    private final StripService stripper;
    private final Supplier<Messages> messages;
    private final Supplier<ReloadReport> reloader;

    /**
     * Creates the actions.
     *
     * @param messages the current texts; asked on every use, because reload replaces them
     * @param reloader reloads everything and reports the outcome
     */
    CommandActions(SpoilService service, OutlandsFoodApi api, StripService stripper, Supplier<Messages> messages,
                   Supplier<ReloadReport> reloader) {
        this.service = service;
        this.api = api;
        this.stripper = stripper;
        this.messages = messages;
        this.reloader = reloader;
    }

    /** {@code reload}: any sender. */
    void reload(CommandSender sender) {
        ReloadReport report = reloader.get();
        messages.get().send(sender, report.messageKey(),
                Placeholder.unparsed("profiles", String.valueOf(report.profiles())),
                Placeholder.unparsed("errors", String.valueOf(report.errors())),
                Placeholder.unparsed("warnings", String.valueOf(report.warnings())));
    }

    /** {@code info}: reads the held item, writes nothing. */
    void info(Player player) {
        ItemStack hand = player.getInventory().getItemInMainHand();
        Optional<Spoilable> spoilable = service.spoilableOf(hand);
        if (spoilable.isEmpty()) {
            messages.get().send(player, MessageKeys.ERROR_NOT_FOOD);
            return;
        }
        ItemInfo info = InfoPlanner.describe(spoilable.get(), service.tagStateOf(hand), service.now());
        InfoRenderer.render(info, profileOf(spoilable.get()).stages().stages(), messages.get())
                .forEach(player::sendMessage);
    }

    /** {@code set <stage|percent>}: sets the spoilage of the held item through the public API. */
    void set(Player player, String argument) {
        ItemStack hand = player.getInventory().getItemInMainHand();
        Optional<Spoilable> spoilable = service.spoilableOf(hand);
        if (spoilable.isEmpty()) {
            messages.get().send(player, MessageKeys.ERROR_NOT_FOOD);
            return;
        }
        if (!(SetArgument.parse(argument, spoilable.get()) instanceof SetArgument.Value value)) {
            messages.get().send(player, MessageKeys.ERROR_BAD_ARGUMENT,
                    Placeholder.unparsed("input", argument.strip()),
                    Placeholder.unparsed("stages", String.join(", ", spoilable.get().stageIds())));
            return;
        }
        boolean written = api.setProgress(hand, value.permille());
        player.getInventory().setItemInMainHand(hand);
        if (!written) {
            messages.get().send(player, MessageKeys.ERROR_NOT_FOOD);
            return;
        }
        reportSet(player, hand, spoilable.get(), argument.strip());
    }

    /** {@code strip}: takes everything of ours off the held item. */
    void strip(Player player) {
        ItemStack hand = player.getInventory().getItemInMainHand();
        boolean done = stripper.strip(hand);
        if (done) {
            player.getInventory().setItemInMainHand(hand);
        }
        messages.get().send(player, done ? MessageKeys.STRIP_DONE : MessageKeys.STRIP_NOTHING);
    }

    /** Tells the real result of {@code set}: the batch rounding makes it differ from the request. */
    private void reportSet(Player player, ItemStack hand, Spoilable spoilable, String requested) {
        int actual = api.getProgress(hand).orElse(0);
        var request = Placeholder.unparsed("requested", requested);
        if (actual >= 1000) {
            messages.get().send(player, MessageKeys.SET_DONE_ROTTEN, request);
            return;
        }
        Optional<StageInfo> stage = api.getStage(hand);
        messages.get().send(player, MessageKeys.SET_DONE,
                Placeholder.unparsed("percent", PercentParser.format(actual)), request,
                Placeholder.component("stage",
                        InfoRenderer.stageText(stage, profileOf(spoilable).stages().stages(), messages.get())));
    }

    private Profile profileOf(Spoilable spoilable) {
        return service.config().profiles().get(spoilable.profileId());
    }
}
