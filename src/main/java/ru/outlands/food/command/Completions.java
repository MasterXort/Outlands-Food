package ru.outlands.food.command;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import ru.outlands.food.service.Spoilable;

/** Tab completion candidates of {@code /outlands-food} (spec 14), without Bukkit. */
public final class Completions {

    private static final List<String> PERCENTS = List.of("0%", "50%", "100%");

    private Completions() {
    }

    /**
     * Candidates for {@code set <Tab>}: the stage ids of the held item's profile, then 0%, 50% and 100%.
     *
     * @param held the profile of the held item; empty when the hand holds no spoiling food
     * @return the candidates; none when there is no food in the hand
     */
    public static List<String> forSet(Optional<Spoilable> held) {
        if (held.isEmpty()) {
            return List.of();
        }
        List<String> all = new ArrayList<>(held.get().stageIds());
        all.addAll(PERCENTS);
        return List.copyOf(all);
    }

    /** The candidates that start with the typed text, ignoring case. */
    public static List<String> matching(List<String> candidates, String typed) {
        String prefix = typed.toLowerCase(Locale.ROOT);
        return candidates.stream().filter(c -> c.toLowerCase(Locale.ROOT).startsWith(prefix)).toList();
    }
}
