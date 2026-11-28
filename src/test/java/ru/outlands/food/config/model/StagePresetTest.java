package ru.outlands.food.config.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import ru.outlands.food.config.ConfigException;

class StagePresetTest {

    private static Stage stage(String id, int untilPermille) {
        return new Stage(id, untilPermille, "<!italic>" + id, 1.0, 1.0, List.of());
    }

    @Test
    void acceptsStrictlyIncreasingThresholdsEndingAtOneHundredPercent() {
        StagePreset preset = new StagePreset("default", List.of(stage("a", 83), stage("b", 750), stage("c", 1000)));
        assertEquals(3, preset.stages().size());
        assertEquals("a", preset.stages().get(0).id());
    }

    @Test
    void acceptsSingleStageUpToOneHundredPercent() {
        new StagePreset("single", List.of(stage("only", 1000)));
    }

    @Test
    void rejectsEmptyPreset() {
        assertThrows(ConfigException.class, () -> new StagePreset("p", List.of()));
    }

    @Test
    void rejectsEqualThresholds() {
        ConfigException e = assertThrows(ConfigException.class,
                () -> new StagePreset("p", List.of(stage("a", 500), stage("b", 500), stage("c", 1000))));
        assertTrue(e.getMessage().contains("'b'"), e.getMessage());
    }

    @Test
    void rejectsDecreasingThresholds() {
        assertThrows(ConfigException.class,
                () -> new StagePreset("p", List.of(stage("a", 600), stage("b", 300), stage("c", 1000))));
    }

    @Test
    void rejectsLastThresholdBelowOneHundredPercent() {
        ConfigException e = assertThrows(ConfigException.class,
                () -> new StagePreset("p", List.of(stage("a", 500), stage("b", 917))));
        assertTrue(e.getMessage().contains("100"), e.getMessage());
    }

    @Test
    void rejectsZeroThresholdOnFirstStage() {
        assertThrows(ConfigException.class, () -> new StagePreset("p", List.of(stage("a", 0), stage("b", 1000))));
    }

    @Test
    void rejectsDuplicateStageIds() {
        assertThrows(ConfigException.class,
                () -> new StagePreset("p", List.of(stage("a", 500), stage("a", 1000))));
    }

    @Test
    void presetIdMustBeAValidIdentifier() {
        assertThrows(ConfigException.class, () -> new StagePreset("Bad Id", List.of(stage("a", 1000))));
    }

    @Test
    void stageRejectsInvalidFields() {
        assertThrows(ConfigException.class, () -> new Stage("Bad Id", 1000, "x", 1.0, 1.0, List.of()));
        assertThrows(ConfigException.class, () -> new Stage("a", 1001, "x", 1.0, 1.0, List.of()));
        assertThrows(ConfigException.class, () -> new Stage("a", 1000, " ", 1.0, 1.0, List.of()));
        assertThrows(ConfigException.class, () -> new Stage("a", 1000, "x", -0.1, 1.0, List.of()));
        assertThrows(ConfigException.class, () -> new Stage("a", 1000, "x", 1.0, Double.NaN, List.of()));
    }

    @Test
    void stageEffectValidatesLevelDurationAndProbability() {
        new StageEffect("hunger", 1, Duration.ofMinutes(3), 1.0);
        assertThrows(ConfigException.class, () -> new StageEffect("hunger", 0, Duration.ofMinutes(3), 1.0));
        assertThrows(ConfigException.class, () -> new StageEffect("hunger", 1, Duration.ZERO, 1.0));
        assertThrows(ConfigException.class, () -> new StageEffect("hunger", 1, Duration.ofMinutes(3), 1.5));
        assertThrows(ConfigException.class, () -> new StageEffect("hunger", 1, Duration.ofMinutes(3), -0.1));
        assertThrows(ConfigException.class, () -> new StageEffect("Hunger!", 1, Duration.ofMinutes(3), 1.0));
    }

    @Test
    void effectTypeAcceptsNamespacedForm() {
        new StageEffect("minecraft:hunger", 1, Duration.ofMinutes(3), 1.0);
    }

    @Test
    void stageListsAreImmutableCopies() {
        ArrayList<Stage> source = new ArrayList<>(List.of(stage("a", 1000)));
        StagePreset preset = new StagePreset("p", source);
        source.add(stage("z", 1000));
        assertEquals(1, preset.stages().size());
        assertThrows(UnsupportedOperationException.class, () -> preset.stages().add(stage("y", 1000)));
    }
}
