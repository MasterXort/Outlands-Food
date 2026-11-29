package ru.outlands.food.command;

import ru.outlands.food.config.ConfigLoadResult;

/**
 * Outcome of a reload, as shown to the admin.
 *
 * @param profiles profiles loaded
 * @param errors   entries rejected
 * @param warnings entries loaded with a remark
 */
public record ReloadReport(int profiles, long errors, long warnings) {

    /** Summarises a config load. */
    public static ReloadReport of(ConfigLoadResult result) {
        return new ReloadReport(result.config().profiles().size(), result.errorCount(), result.warningCount());
    }

    /** The {@code messages.yml} key that tells this outcome. */
    public String messageKey() {
        return errors == 0 ? MessageKeys.RELOAD_SUCCESS : MessageKeys.RELOAD_WITH_ERRORS;
    }
}
