package ru.outlands.food.api;

/**
 * A spoilage stage of an item, as returned by {@link OutlandsFoodApi#getStage}.
 *
 * <p>Stage {@code index} covers the progress range {@code [startPermille, endPermille)}. Progress is measured in
 * permille of the item's lifetime (see {@link OutlandsFoodApi}).
 *
 * @param id            stage id from {@code stages.yml}, for example {@code "stale"}
 * @param index         position of the stage in its preset, 0 for the first (freshest) stage
 * @param startPermille first progress value of the stage, 0 for the first stage
 * @param endPermille   progress at which the next stage starts (exclusive); 1000 for the last stage, after which
 *                      the food rots
 */
public record StageInfo(String id, int index, int startPermille, int endPermille) {
}
