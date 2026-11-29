package ru.outlands.food.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.tree.LiteralCommandNode;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Supplier;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import ru.outlands.food.api.OutlandsFoodApi;
import ru.outlands.food.service.SpoilService;
import ru.outlands.food.service.Spoilable;
import ru.outlands.food.service.StripService;

/**
 * The Brigadier tree of {@code /outlands-food} (spec 14): the root, no aliases, and the four subcommands
 * {@link Subcommand}. Each literal {@code requires} its permission, so a sender neither sees nor can run a
 * subcommand they have no right to. Thin: everything that decides something lives in {@link CommandActions} and the
 * classes next to it.
 */
public final class FoodCommand {

    /** Name of the root command. */
    public static final String ROOT = "outlands-food";
    private static final String VALUE = "value";

    private final CommandActions actions;
    private final SpoilService service;
    private final Supplier<Messages> messages;

    private FoodCommand(CommandActions actions, SpoilService service, Supplier<Messages> messages) {
        this.actions = actions;
        this.service = service;
        this.messages = messages;
    }

    /**
     * Builds the command tree, ready for {@code Commands.register}.
     *
     * @param service  the spoilage service ({@code info} reads marks through it)
     * @param api      the public API ({@code set} goes through it)
     * @param stripper does {@code strip}
     * @param messages the current texts; asked on every use, because reload replaces them
     * @param reloader reloads everything and reports the outcome
     */
    public static LiteralCommandNode<CommandSourceStack> create(SpoilService service, OutlandsFoodApi api,
                                                                StripService stripper, Supplier<Messages> messages,
                                                                Supplier<ReloadReport> reloader) {
        CommandActions actions = new CommandActions(service, api, stripper, messages, reloader);
        return new FoodCommand(actions, service, messages).node();
    }

    private LiteralCommandNode<CommandSourceStack> node() {
        return Commands.literal(ROOT)
                .requires(source -> !Subcommand.visibleTo(source.getSender()::hasPermission).isEmpty())
                .then(literal(Subcommand.RELOAD).executes(ctx -> run(ctx, Subcommand.RELOAD, actions::reload)))
                .then(literal(Subcommand.INFO).executes(ctx -> runForPlayer(ctx, Subcommand.INFO, actions::info)))
                .then(literal(Subcommand.SET).then(Commands.argument(VALUE, StringArgumentType.greedyString())
                        .suggests((ctx, builder) -> {
                            Completions.matching(Completions.forSet(heldFood(ctx.getSource().getSender())),
                                    builder.getRemaining()).forEach(builder::suggest);
                            return builder.buildFuture();
                        })
                        .executes(ctx -> runForPlayer(ctx, Subcommand.SET,
                                player -> actions.set(player, StringArgumentType.getString(ctx, VALUE))))))
                .then(literal(Subcommand.STRIP).executes(ctx -> runForPlayer(ctx, Subcommand.STRIP, actions::strip)))
                .build();
    }

    private static LiteralArgumentBuilder<CommandSourceStack> literal(Subcommand subcommand) {
        return Commands.literal(subcommand.literal())
                .requires(source -> source.getSender().hasPermission(subcommand.permission()));
    }

    /** The profile of the food the sender holds; empty for a console or a hand without spoiling food. */
    private Optional<Spoilable> heldFood(CommandSender sender) {
        if (sender instanceof Player player) {
            return service.spoilableOf(player.getInventory().getItemInMainHand());
        }
        return Optional.empty();
    }

    /**
     * Runs an action for a sender. {@code requires} already hides the subcommand from a sender without the
     * permission; the check here covers a permission that was taken away after the command was parsed.
     */
    private int run(CommandContext<CommandSourceStack> ctx, Subcommand subcommand, Consumer<CommandSender> action) {
        CommandSender sender = ctx.getSource().getSender();
        if (!sender.hasPermission(subcommand.permission())) {
            messages.get().send(sender, MessageKeys.ERROR_NO_PERMISSION);
            return 0;
        }
        action.accept(sender);
        return Command.SINGLE_SUCCESS;
    }

    private int runForPlayer(CommandContext<CommandSourceStack> ctx, Subcommand subcommand, Consumer<Player> action) {
        return run(ctx, subcommand, sender -> {
            if (sender instanceof Player player) {
                action.accept(player);
            } else {
                messages.get().send(sender, MessageKeys.ERROR_PLAYER_ONLY);
            }
        });
    }
}
