package ru.outlands.food.core;

import java.util.Objects;
import ru.outlands.food.config.model.Profile;

/**
 * The part of a profile that the spoilage math needs.
 *
 * @param lifetimeMs time from fresh to 100% spoilage, positive
 * @param stages     stage thresholds
 * @param batchMs    batch step the anchor is rounded down to, positive
 */
public record SpoilCurve(long lifetimeMs, StageBounds stages, long batchMs) {

    /** Validates the fields. */
    public SpoilCurve {
        Objects.requireNonNull(stages, "stages");
        if (lifetimeMs <= 0) {
            throw new IllegalArgumentException("lifetime must be positive, got " + lifetimeMs);
        }
        if (batchMs <= 0) {
            throw new IllegalArgumentException("batch must be positive, got " + batchMs);
        }
    }

    /** Builds the curve of a config profile. */
    public static SpoilCurve of(Profile profile) {
        return new SpoilCurve(profile.lifetime().toMillis(), StageBounds.of(profile.stages()),
                profile.batch().toMillis());
    }
}
