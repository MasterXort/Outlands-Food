package ru.outlands.food.core;

import java.util.List;
import ru.outlands.food.config.model.Stage;
import ru.outlands.food.config.model.StagePreset;

/**
 * Stage thresholds of a preset as integer permille, without any other stage data.
 *
 * <p>Stage {@code i} covers {@code [start(i), end(i))}. Thresholds strictly increase and the last one is 1000.
 */
public final class StageBounds {

    private final int[] ends;

    private StageBounds(int[] ends) {
        this.ends = ends;
    }

    /**
     * Creates bounds from "until" thresholds.
     *
     * @param untilPermille strictly increasing thresholds, the last one must be 1000
     * @throws IllegalArgumentException if the thresholds are empty, not strictly increasing or do not end at 1000
     */
    public static StageBounds of(int... untilPermille) {
        if (untilPermille.length == 0) {
            throw new IllegalArgumentException("no stage thresholds");
        }
        int previous = 0;
        for (int until : untilPermille) {
            if (until <= previous) {
                throw new IllegalArgumentException("thresholds must be positive and strictly increasing, got "
                        + until + " after " + previous);
            }
            previous = until;
        }
        if (previous != 1000) {
            throw new IllegalArgumentException("the last threshold must be 1000, got " + previous);
        }
        return new StageBounds(untilPermille.clone());
    }

    /** Creates bounds from the thresholds of a config preset. */
    public static StageBounds of(StagePreset preset) {
        List<Stage> stages = preset.stages();
        return of(stages.stream().mapToInt(Stage::untilPermille).toArray());
    }

    /** Number of stages. */
    public int count() {
        return ends.length;
    }

    /** Start of stage {@code index} in permille: the previous threshold, 0 for the first stage. */
    public int start(int index) {
        if (index < 0 || index >= ends.length) {
            throw new IndexOutOfBoundsException("stage " + index + " of " + ends.length);
        }
        return index == 0 ? 0 : ends[index - 1];
    }

    /** End of stage {@code index} in permille (exclusive): its "until" threshold. */
    public int end(int index) {
        if (index < 0 || index >= ends.length) {
            throw new IndexOutOfBoundsException("stage " + index + " of " + ends.length);
        }
        return ends[index];
    }
}
