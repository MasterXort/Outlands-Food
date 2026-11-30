package ru.outlands.food.config.model;

import java.time.Duration;
import java.util.Set;
import ru.outlands.food.config.ConfigException;

/**
 * General settings from {@code config.yml}.
 *
 * @param batch        rounding step for freshness batches (same batch = stackable)
 * @param scanInterval how often online players' inventories are re-checked
 * @param timeScale    debug time multiplier, 1.0 on a live server
 * @param logLevel     log verbosity
 * @param refuseStages ids of the stages whose food a shop does not take in a trade
 *                     ({@code shopkeepers.refuse_stages}); empty = shops take food of any stage
 */
public record Settings(Duration batch, Duration scanInterval, double timeScale, LogLevel logLevel,
                       Set<String> refuseStages) {

    /** Stages a shop refuses unless configured otherwise. */
    public static final Set<String> DEFAULT_REFUSE_STAGES = Set.of("spoiled");

    /** Settings with the default refused stages. */
    public Settings(Duration batch, Duration scanInterval, double timeScale, LogLevel logLevel) {
        this(batch, scanInterval, timeScale, logLevel, DEFAULT_REFUSE_STAGES);
    }


    /** Validates the fields. */
    public Settings {
        Checks.positive(batch, "settings.batch");
        Checks.positive(scanInterval, "settings.scan_interval");
        requireTimeScale(timeScale);
        if (logLevel == null) {
            throw new ConfigException("debug.log_level is missing");
        }
        refuseStages = Set.copyOf(refuseStages);
    }

    /**
     * Checks a time scale value.
     *
     * @param timeScale value to check
     * @return the same value
     * @throws ConfigException if it is not a finite number greater than zero
     */
    public static double requireTimeScale(double timeScale) {
        if (!Double.isFinite(timeScale) || timeScale <= 0) {
            throw new ConfigException("must be a number > 0, got " + timeScale);
        }
        return timeScale;
    }

    /** Defaults from the spec: batch 30m, scan interval 60s, time scale 1.0, log level info. */
    public static Settings defaults() {
        return new Settings(Duration.ofMinutes(30), Duration.ofSeconds(60), 1.0, LogLevel.INFO);
    }
}
