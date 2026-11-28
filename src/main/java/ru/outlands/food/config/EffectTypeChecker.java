package ru.outlands.food.config;

/**
 * Extension point: decides whether an effect {@code type} of {@code stages.yml} names a real potion effect.
 *
 * <p>The loader checks only the key <em>format</em> itself (see
 * {@link ru.outlands.food.config.model.StageEffect}); the lookup needs the game registry and is delegated here, so
 * the loader stays testable without a server.
 */
@FunctionalInterface
public interface EffectTypeChecker {

    /**
     * Checks one effect type.
     *
     * @param type key as written in the config, e.g. {@code hunger} or {@code minecraft:hunger}
     * @return whether such an effect exists
     */
    boolean exists(String type);

    /**
     * A checker that accepts every well-formed type, for tests that have no registry.
     *
     * @return checker that always answers {@code true}
     */
    static EffectTypeChecker formatOnly() {
        return type -> true;
    }
}
