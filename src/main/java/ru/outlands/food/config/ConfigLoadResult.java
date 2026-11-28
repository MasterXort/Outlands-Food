package ru.outlands.food.config;

import java.util.List;

/**
 * Result of {@link ConfigLoader#load}: the valid part of the configs plus everything that went wrong.
 *
 * @param config what loaded successfully
 * @param issues errors and warnings, in the order found
 */
public record ConfigLoadResult(FoodConfig config, List<ConfigIssue> issues) {

    /** Copies the issue list. */
    public ConfigLoadResult {
        issues = List.copyOf(issues);
    }

    /** Number of {@link ConfigIssue.Severity#ERROR} issues. */
    public long errorCount() {
        return issues.stream().filter(i -> i.severity() == ConfigIssue.Severity.ERROR).count();
    }

    /** Number of {@link ConfigIssue.Severity#WARNING} issues. */
    public long warningCount() {
        return issues.size() - errorCount();
    }
}
