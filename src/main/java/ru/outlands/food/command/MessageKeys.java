package ru.outlands.food.command;

/** The keys of {@code messages.yml} the code uses. A test checks that the shipped file has every one of them. */
public final class MessageKeys {

    /** Reload finished without errors. Placeholders: profiles, warnings. */
    public static final String RELOAD_SUCCESS = "reload.success";
    /** Reload finished, some entries were rejected. Placeholders: profiles, errors, warnings. */
    public static final String RELOAD_WITH_ERRORS = "reload.with_errors";

    /** Info of food with a mark. Placeholders: profile, stage, percent, rate, anchor. */
    public static final String INFO_MARKED = "info.marked";
    /** Info of food without a mark. Placeholders: profile, stage. */
    public static final String INFO_UNMARKED = "info.unmarked";
    /** Info of food with a damaged mark. Placeholders: profile, stage. */
    public static final String INFO_CORRUPT = "info.corrupt";
    /** Info of food with a mark of a newer version. Placeholders: profile, version. */
    public static final String INFO_UNREADABLE = "info.unreadable";
    /** Shown in place of the stage of rotten food. */
    public static final String INFO_ROTTEN_STAGE = "info.rotten_stage";

    /** {@code set} succeeded. Placeholders: percent, requested, stage. */
    public static final String SET_DONE = "set.done";
    /** {@code set} wrote a fully spoiled mark. Placeholders: requested. */
    public static final String SET_DONE_ROTTEN = "set.done_rotten";

    /** {@code strip} removed something. */
    public static final String STRIP_DONE = "strip.done";
    /** {@code strip} found nothing of ours. */
    public static final String STRIP_NOTHING = "strip.nothing";

    /** A shop refused food because of its stage. Placeholders: stage. */
    public static final String SHOPKEEPERS_REFUSED = "shopkeepers.refused";

    /** The sender lacks the permission. */
    public static final String ERROR_NO_PERMISSION = "errors.no_permission";
    /** The command needs a player. */
    public static final String ERROR_PLAYER_ONLY = "errors.player_only";
    /** The hand holds no food with a profile. */
    public static final String ERROR_NOT_FOOD = "errors.not_food";
    /** The argument of {@code set} is not a stage or a percentage. Placeholders: input, stages. */
    public static final String ERROR_BAD_ARGUMENT = "errors.bad_argument";

    private MessageKeys() {
    }
}
