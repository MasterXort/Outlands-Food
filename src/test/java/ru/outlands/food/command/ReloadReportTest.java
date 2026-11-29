package ru.outlands.food.command;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import ru.outlands.food.config.ConfigIssue;
import ru.outlands.food.config.ConfigLoadResult;
import ru.outlands.food.config.FoodConfig;
import ru.outlands.food.config.model.Settings;

class ReloadReportTest {

    private static ConfigLoadResult result(ConfigIssue... issues) {
        return new ConfigLoadResult(new FoodConfig(Settings.defaults(), Map.of(), Map.of(), Map.of(), Map.of()),
                List.of(issues));
    }

    private static ConfigIssue error() {
        return new ConfigIssue(ConfigIssue.Severity.ERROR, "profiles/a.yml", "x", "bad");
    }

    private static ConfigIssue warning() {
        return new ConfigIssue(ConfigIssue.Severity.WARNING, "config.yml", null, "hmm");
    }

    @Test
    void countsProfilesErrorsAndWarnings() {
        ReloadReport report = ReloadReport.of(result(error(), warning(), error()));
        assertEquals(new ReloadReport(0, 2, 1), report);
    }

    @Test
    void aCleanReloadUsesTheSuccessMessage() {
        assertEquals(MessageKeys.RELOAD_SUCCESS, ReloadReport.of(result(warning())).messageKey());
    }

    @Test
    void aReloadWithErrorsUsesTheErrorMessage() {
        assertEquals(MessageKeys.RELOAD_WITH_ERRORS, ReloadReport.of(result(error())).messageKey());
    }
}
