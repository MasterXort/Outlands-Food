package ru.outlands.food.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** A typo in an effect {@code type} of {@code stages.yml} is a load error (spec 7.1, moved here from stage 2). */
class EffectTypeCheckTest {

    private static final String STAGES = """
            presets:
              good:
                - { id: fresh, until: 50%, display: "Fresh", food: 1.0, saturation: 1.0 }
                - id: spoiled
                  until: 100%
                  display: "Spoiled"
                  food: 0.1
                  saturation: 0.1
                  effects:
                    - { type: hunger, level: 1, duration: 3m }
              typo:
                - { id: fresh, until: 50%, display: "Fresh", food: 1.0, saturation: 1.0 }
                - id: spoiled
                  until: 100%
                  display: "Spoiled"
                  food: 0.1
                  saturation: 0.1
                  effects:
                    - { type: hungerr, level: 1, duration: 3m }
            """;

    @TempDir
    Path dir;

    private void write(String relative, String content) throws IOException {
        Path file = dir.resolve(relative);
        Files.createDirectories(file.getParent());
        Files.writeString(file, content, StandardCharsets.UTF_8);
    }

    private ConfigLoadResult load(EffectTypeChecker effects) throws IOException {
        write("stages.yml", STAGES);
        write("rot_groups.yml", ConfigLoaderTest.ROT);
        write("profiles/a.yml", """
                bread: { items: ["minecraft:bread"], lifetime: 24h, stages: good, rot: rotten_scraps }
                cake:  { items: ["minecraft:cake"], lifetime: 24h, stages: typo, rot: rotten_scraps }
                """);
        return new ConfigLoader(ItemKeyChecker.formatOnly(), effects).load(dir);
    }

    @Test
    void unknownEffectTypeRejectsThePresetWithAnError() throws IOException {
        ConfigLoadResult r = load(type -> type.equals("hunger") || type.equals("minecraft:hunger"));
        assertEquals(Set.of("good"), r.config().presets().keySet());
        assertTrue(ConfigLoaderTest.anyIssue(r, ConfigIssue.Severity.ERROR, "stages.yml", "typo"));
        assertTrue(r.issues().stream().anyMatch(i -> i.message().contains("hungerr")), r.issues().toString());
    }

    @Test
    void profileOfARejectedPresetIsRejectedAndOthersLoad() throws IOException {
        ConfigLoadResult r = load(type -> type.equals("hunger"));
        assertEquals(Set.of("bread"), r.config().profiles().keySet());
        assertTrue(ConfigLoaderTest.anyIssue(r, ConfigIssue.Severity.ERROR, "profiles/a.yml", "cake"));
    }

    @Test
    void anyTypeCheckerAcceptsEverything() throws IOException {
        ConfigLoadResult r = load(EffectTypeChecker.formatOnly());
        assertEquals(Set.of("good", "typo"), r.config().presets().keySet());
        assertEquals(0, r.errorCount());
    }
}
