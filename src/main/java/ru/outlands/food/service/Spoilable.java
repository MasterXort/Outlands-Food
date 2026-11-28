package ru.outlands.food.service;

import java.util.List;
import ru.outlands.food.config.model.Profile;
import ru.outlands.food.config.model.Stage;
import ru.outlands.food.core.SpoilCurve;

/**
 * The part of a profile that {@link InspectPlanner} needs, built once per profile because inspect is hot.
 *
 * @param profileId profile id
 * @param curve     lifetime, stage thresholds and batch
 * @param stageIds  stage ids in order, parallel to the curve's stages
 */
public record Spoilable(String profileId, SpoilCurve curve, List<String> stageIds) {

    /** Copies the stage id list. */
    public Spoilable {
        stageIds = List.copyOf(stageIds);
    }

    /** Builds the spoilable view of a config profile. */
    public static Spoilable of(Profile profile) {
        return new Spoilable(profile.id(), SpoilCurve.of(profile),
                profile.stages().stages().stream().map(Stage::id).toList());
    }
}
