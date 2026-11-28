package ru.outlands.food.core;

/**
 * The spoilage mark of one item (spec 3.4).
 *
 * @param profile    id of the profile the item spoils by
 * @param anchor     epoch ms, rounded down to the batch; the age is {@code rate * (now - anchor)}
 * @param rate       spoilage speed, 1.0 for normal; finite
 * @param shownStage id of the stage currently shown in lore and components, {@code null} if nothing was shown yet
 */
public record SpoilData(String profile, long anchor, double rate, String shownStage) {

    /** Validates the fields. */
    public SpoilData {
        if (profile == null || profile.isBlank()) {
            throw new IllegalArgumentException("profile id is empty");
        }
        if (!Double.isFinite(rate)) {
            throw new IllegalArgumentException("rate must be finite, got " + rate);
        }
    }

    /** Copy with another anchor and rate (after a settle or a fresh mark). */
    public SpoilData withAnchorAndRate(long newAnchor, double newRate) {
        return new SpoilData(profile, newAnchor, newRate, shownStage);
    }

    /** Copy with another rate. */
    public SpoilData withRate(double newRate) {
        return new SpoilData(profile, anchor, newRate, shownStage);
    }

    /** Copy with another profile id. */
    public SpoilData withProfile(String newProfile) {
        return new SpoilData(newProfile, anchor, rate, shownStage);
    }

    /** Copy with another shown stage id ({@code null} for none). */
    public SpoilData withShownStage(String stageId) {
        return new SpoilData(profile, anchor, rate, stageId);
    }
}
