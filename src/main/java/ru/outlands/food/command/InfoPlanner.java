package ru.outlands.food.command;

import ru.outlands.food.core.SpoilData;
import ru.outlands.food.core.SpoilMath;
import ru.outlands.food.core.TagState;
import ru.outlands.food.service.Spoilable;
import ru.outlands.food.service.StageLookup;

/**
 * Works out what {@code info} shows. Read-only by construction: it takes the mark as it was read and never marks,
 * settles or rewrites anything.
 */
public final class InfoPlanner {

    private InfoPlanner() {
    }

    /**
     * Describes an item.
     *
     * @param spoilable the item's profile
     * @param tags      the mark found on the item
     * @param now       spoilage time (epoch ms, debug time scale applied)
     * @return what to show
     */
    public static ItemInfo describe(Spoilable spoilable, TagState tags, long now) {
        return switch (tags) {
            case TagState.Present present -> marked(spoilable, present.data(), now);
            case TagState.Absent absent -> unmarked(spoilable, false);
            case TagState.Corrupt corrupt -> unmarked(spoilable, true);
            case TagState.Unsupported unsupported -> new ItemInfo.Unreadable(spoilable.profileId(),
                    unsupported.version());
        };
    }

    private static ItemInfo marked(Spoilable spoilable, SpoilData data, long now) {
        int progress = SpoilMath.progressPermille(data.anchor(), data.rate(), now, spoilable.curve().lifetimeMs());
        return new ItemInfo.Marked(spoilable.profileId(), progress, StageLookup.at(spoilable, progress),
                data.rate(), data.anchor());
    }

    private static ItemInfo unmarked(Spoilable spoilable, boolean corrupt) {
        return new ItemInfo.Unmarked(spoilable.profileId(), StageLookup.at(spoilable, 0).orElseThrow(), corrupt);
    }
}
