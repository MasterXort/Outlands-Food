package ru.outlands.food.command;

import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;

/**
 * The subcommands of {@code /outlands-food} (spec 14). One place for the literal and the permission, so the command
 * tree, the tab completion and {@code plugin.yml} cannot drift apart.
 */
public enum Subcommand {
    /** Reloads all configs. */
    RELOAD("reload"),
    /** Shows the spoilage data of the held item. */
    INFO("info"),
    /** Sets the spoilage of the held item. */
    SET("set"),
    /** Removes everything the plugin added to the held item. */
    STRIP("strip");

    private final String literal;

    Subcommand(String literal) {
        this.literal = literal;
    }

    /** The word typed after {@code /outlands-food}. */
    public String literal() {
        return literal;
    }

    /** The permission node, {@code outlands-food.<literal>}. */
    public String permission() {
        return "outlands-food." + literal;
    }

    /**
     * The subcommands a sender may use (spec 14: tab completion offers only these).
     *
     * @param hasPermission tells whether the sender holds a permission node
     * @return the permitted subcommands in declaration order
     */
    public static List<Subcommand> visibleTo(Predicate<String> hasPermission) {
        return Arrays.stream(values()).filter(subcommand -> hasPermission.test(subcommand.permission())).toList();
    }
}
