package ru.outlands.food.core;

/**
 * Reads and writes the item mark (spec 3.4) through a {@link TagView} / {@link TagStore}.
 *
 * <p>{@link #KEY_FROZEN_AGE} is reserved for frozen food: it is never written, and an existing value is left alone.
 */
public final class PdcCodec {

    /** Current format version, written to {@link #KEY_DATA_VERSION}. */
    public static final int DATA_VERSION = 1;

    /** Format version. */
    public static final String KEY_DATA_VERSION = "data_version";
    /** Profile id. */
    public static final String KEY_PROFILE = "profile";
    /** Anchor, epoch ms. */
    public static final String KEY_ANCHOR = "anchor";
    /** Spoilage rate. */
    public static final String KEY_RATE = "rate";
    /** Stage id shown in lore and components. */
    public static final String KEY_SHOWN_STAGE = "shown_stage";
    /** Reserved for frozen food, not used yet. */
    public static final String KEY_FROZEN_AGE = "frozen_age";

    private PdcCodec() {
    }

    /**
     * Reads the mark.
     *
     * @return {@link TagState.Absent} without a version key, {@link TagState.Unsupported} for a newer version,
     *         {@link TagState.Corrupt} for unreadable data, otherwise {@link TagState.Present}
     */
    public static TagState read(TagView tags) {
        try {
            Integer version = tags.getInt(KEY_DATA_VERSION);
            if (version == null) {
                return new TagState.Absent();
            }
            if (version > DATA_VERSION) {
                return new TagState.Unsupported(version);
            }
            if (version < DATA_VERSION) {
                return new TagState.Corrupt("unknown format version " + version);
            }
            String profile = tags.getString(KEY_PROFILE);
            Long anchor = tags.getLong(KEY_ANCHOR);
            Double rate = tags.getDouble(KEY_RATE);
            if (profile == null || anchor == null || rate == null) {
                return new TagState.Corrupt("profile, anchor or rate is missing");
            }
            if (profile.isBlank() || !Double.isFinite(rate)) {
                return new TagState.Corrupt("profile is blank or rate is not finite");
            }
            return new TagState.Present(new SpoilData(profile, anchor, rate, tags.getString(KEY_SHOWN_STAGE)));
        } catch (IllegalArgumentException e) {
            return new TagState.Corrupt("a value has the wrong type: " + e.getMessage());
        }
    }

    /** Writes the mark; a {@code null} shown stage removes the key. */
    public static void write(TagStore tags, SpoilData data) {
        tags.setInt(KEY_DATA_VERSION, DATA_VERSION);
        tags.setString(KEY_PROFILE, data.profile());
        tags.setLong(KEY_ANCHOR, data.anchor());
        tags.setDouble(KEY_RATE, data.rate());
        if (data.shownStage() == null) {
            tags.remove(KEY_SHOWN_STAGE);
        } else {
            tags.setString(KEY_SHOWN_STAGE, data.shownStage());
        }
    }
}
