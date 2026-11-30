package ru.outlands.food.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.outlands.food.config.model.ItemKey;
import ru.outlands.food.config.model.LogLevel;
import ru.outlands.food.config.model.Profile;
import ru.outlands.food.config.model.StagePreset;

class ConfigLoaderTest {

    static final String STAGES = """
            presets:
              default:
                - { id: fresh,   until: 8.3%, display: "<!italic><green>Fresh", food: 1.0, saturation: 1.0 }
                - { id: stale,   until: 75%,  display: "<!italic><yellow>Stale", food: 1.0, saturation: 1.0 }
                - id: old
                  until: 91.7%
                  display: "<!italic><gold>Old"
                  food: 0.5
                  saturation: 0.5
                - id: spoiled
                  until: 100%
                  display: "<!italic><red>Spoiled"
                  food: 0.1
                  saturation: 0.1
                  effects:
                    - { type: hunger, level: 1, duration: 3m, probability: 1.0 }
              short:
                - { id: good, until: 50%, display: "Good", food: 1.0, saturation: 1.0 }
                - { id: bad, until: 100%, display: "Bad", food: 0.0, saturation: 0.0 }
            """;

    static final String ROT = """
            groups:
              rotten_scraps:
                item: "nexo:rotten_scraps"
                compostable: true
                compost_chance: 0.65
              rotten_bowl:
                item: "nexo:rotten_bowl"
                empty_into: "minecraft:bowl"
                compostable: true
                compost_chance: 0.65
            """;

    static final String PROFILES = """
            bread: { items: ["minecraft:bread"], lifetime: 24h, stages: default, rot: rotten_scraps }
            stew:  { items: ["minecraft:mushroom_stew"], lifetime: 12h, stages: short, rot: rotten_bowl, batch: 10m }
            """;

    @TempDir
    Path dir;

    private ConfigLoader loader = new ConfigLoader(ItemKeyChecker.formatOnly());

    @BeforeEach
    void writeValidBaseline() throws IOException {
        write("config.yml", """
                settings:
                  batch: 30m
                  scan_interval: 60s
                debug:
                  time_scale: 1.0
                  log_level: info
                """);
        write("stages.yml", STAGES);
        write("rot_groups.yml", ROT);
        write("profiles/a.yml", PROFILES);
    }

    void write(String relative, String content) throws IOException {
        Path file = dir.resolve(relative);
        Files.createDirectories(file.getParent());
        Files.writeString(file, content, StandardCharsets.UTF_8);
    }

    ConfigLoadResult load() {
        return loader.load(dir);
    }

    static boolean anyIssue(ConfigLoadResult r, ConfigIssue.Severity severity, String file, String entry) {
        return r.issues().stream().anyMatch(i -> i.severity() == severity && file.equals(i.file())
                && (entry == null || entry.equals(i.entry())));
    }

    // ---- the happy path ----

    @Test
    void loadsValidConfigWithoutIssues() {
        ConfigLoadResult r = load();
        assertEquals(List.of(), r.issues());
        assertEquals(Set.of("default", "short"), r.config().presets().keySet());
        assertEquals(Set.of("rotten_scraps", "rotten_bowl"), r.config().rotGroups().keySet());
        assertEquals(Set.of("bread", "stew"), r.config().profiles().keySet());
    }

    @Test
    void storesThresholdsAsIntegerPermille() {
        StagePreset preset = load().config().presets().get("default");
        assertEquals(List.of(83, 750, 917, 1000),
                preset.stages().stream().map(s -> s.untilPermille()).toList());
    }

    @Test
    void parsesEffects() {
        var spoiled = load().config().presets().get("default").stages().get(3);
        assertEquals(1, spoiled.effects().size());
        var effect = spoiled.effects().get(0);
        assertEquals("hunger", effect.type());
        assertEquals(0, effect.amplifier());
        assertEquals(Duration.ofMinutes(3), effect.duration());
        assertEquals(1.0, effect.probability());
        assertEquals(0.5, load().config().presets().get("default").stages().get(2).foodMultiplier());
    }

    @Test
    void profileResolvesReferencesAndBatch() {
        FoodConfig config = load().config();
        Profile bread = config.profiles().get("bread");
        assertEquals("default", bread.stages().id());
        assertEquals("rotten_scraps", bread.rot().id());
        assertEquals(Duration.ofHours(24), bread.lifetime());
        assertEquals(Duration.ofMinutes(30), bread.batch(), "falls back to settings.batch");
        assertEquals(Duration.ofMinutes(10), config.profiles().get("stew").batch(), "profile override");
        assertEquals(Optional.of(ItemKey.parse("minecraft:bowl")),
                config.profiles().get("stew").rot().emptyInto());
    }

    @Test
    void looksUpProfileByItemKey() {
        FoodConfig config = load().config();
        assertEquals("bread", config.profileFor(ItemKey.parse("minecraft:bread")).orElseThrow().id());
        assertTrue(config.profileFor(ItemKey.parse("minecraft:apple")).isEmpty());
        assertTrue(config.profileFor(ItemKey.parse("nexo:bread")).isEmpty(), "no fallback between namespaces");
    }

    @Test
    void readsSettings() {
        var settings = load().config().settings();
        assertEquals(Duration.ofMinutes(30), settings.batch());
        assertEquals(Duration.ofSeconds(60), settings.scanInterval());
        assertEquals(1.0, settings.timeScale());
        assertEquals(LogLevel.INFO, settings.logLevel());
    }

    // ---- settings ----

    @Test
    void invalidSettingFieldIsAnErrorAndFallsBackToDefault() throws IOException {
        write("config.yml", """
                settings:
                  batch: soon
                  scan_interval: 30s
                """);
        ConfigLoadResult r = load();
        assertTrue(anyIssue(r, ConfigIssue.Severity.ERROR, "config.yml", null));
        assertEquals(Duration.ofMinutes(30), r.config().settings().batch());
        assertEquals(Duration.ofSeconds(30), r.config().settings().scanInterval());
        assertEquals(2, r.config().profiles().size(), "profiles still load");
    }

    @Test
    void timeScaleOtherThanOneWarns() throws IOException {
        write("config.yml", """
                debug:
                  time_scale: 60
                """);
        ConfigLoadResult r = load();
        assertEquals(60.0, r.config().settings().timeScale());
        assertTrue(anyIssue(r, ConfigIssue.Severity.WARNING, "config.yml", null));
        assertEquals(0, r.errorCount());
    }

    // ---- shopkeepers.refuse_stages ----

    @Test
    void refusedTradeStagesDefaultToSpoiledOnly() {
        assertEquals(java.util.Set.of("spoiled"), load().config().settings().refuseStages());
    }

    @Test
    void readsRefusedTradeStages() throws IOException {
        write("config.yml", """
                shopkeepers:
                  refuse_stages: [spoiled, old]
                """);
        ConfigLoadResult r = load();
        assertEquals(java.util.Set.of("spoiled", "old"), r.config().settings().refuseStages());
        assertEquals(0, r.errorCount());
    }

    @Test
    void emptyRefusedTradeStagesListAllowsEverything() throws IOException {
        write("config.yml", """
                shopkeepers:
                  refuse_stages: []
                """);
        ConfigLoadResult r = load();
        assertTrue(r.config().settings().refuseStages().isEmpty());
        assertEquals(0, r.errorCount());
    }

    @Test
    void refusedStageThatNoPresetHasWarns() throws IOException {
        write("config.yml", """
                shopkeepers:
                  refuse_stages: [old, rotten]
                """);
        ConfigLoadResult r = load();
        assertEquals(java.util.Set.of("old", "rotten"), r.config().settings().refuseStages());
        assertTrue(anyIssue(r, ConfigIssue.Severity.WARNING, "config.yml", null));
        assertEquals(0, r.errorCount());
    }

    @Test
    void badRefusedTradeStagesIsAnErrorAndFallsBackToDefault() throws IOException {
        write("config.yml", """
                shopkeepers:
                  refuse_stages: spoiled
                """);
        ConfigLoadResult r = load();
        assertTrue(anyIssue(r, ConfigIssue.Severity.ERROR, "config.yml", null));
        assertEquals(java.util.Set.of("spoiled"), r.config().settings().refuseStages());
    }

    @Test
    void missingConfigYmlFallsBackToDefaultsWithWarning() throws IOException {
        Files.delete(dir.resolve("config.yml"));
        ConfigLoadResult r = load();
        assertEquals(Duration.ofMinutes(30), r.config().settings().batch());
        assertTrue(anyIssue(r, ConfigIssue.Severity.WARNING, "config.yml", null));
        assertEquals(0, r.errorCount());
    }

    @Test
    void unknownKeysWarn() throws IOException {
        write("config.yml", """
                settings:
                  batch: 30m
                  batsh: 10m
                """);
        assertTrue(anyIssue(load(), ConfigIssue.Severity.WARNING, "config.yml", null));
    }

    // ---- percent rounding ----

    @Test
    void thresholdWithTooManyDigitsIsRoundedWithWarning() throws IOException {
        write("stages.yml", """
                presets:
                  default:
                    - { id: a, until: 8.35%, display: "A", food: 1.0, saturation: 1.0 }
                    - { id: b, until: 100%, display: "B", food: 1.0, saturation: 1.0 }
                  short:
                    - { id: a, until: 100%, display: "A", food: 1.0, saturation: 1.0 }
                """);
        ConfigLoadResult r = load();
        assertEquals(84, r.config().presets().get("default").stages().get(0).untilPermille());
        assertTrue(anyIssue(r, ConfigIssue.Severity.WARNING, "stages.yml", "default"));
        assertEquals(0, r.errorCount());
    }

    @Test
    void numericThresholdsWithoutPercentSignWork() throws IOException {
        write("stages.yml", """
                presets:
                  default:
                    - { id: a, until: 8.3, display: "A", food: 1.0, saturation: 1.0 }
                    - { id: b, until: 100, display: "B", food: 1.0, saturation: 1.0 }
                  short:
                    - { id: a, until: 100, display: "A", food: 1.0, saturation: 1.0 }
                """);
        ConfigLoadResult r = load();
        assertEquals(List.of(83, 1000),
                r.config().presets().get("default").stages().stream().map(s -> s.untilPermille()).toList());
        assertEquals(List.of(), r.issues());
    }

    // ---- presets ----

    @Test
    void presetWithNonIncreasingThresholdsIsRejectedAndDependentProfilesFail() throws IOException {
        write("stages.yml", """
                presets:
                  default:
                    - { id: a, until: 50%, display: "A", food: 1.0, saturation: 1.0 }
                    - { id: b, until: 50%, display: "B", food: 1.0, saturation: 1.0 }
                    - { id: c, until: 100%, display: "C", food: 1.0, saturation: 1.0 }
                  short:
                    - { id: a, until: 100%, display: "A", food: 1.0, saturation: 1.0 }
                """);
        ConfigLoadResult r = load();
        assertFalse(r.config().presets().containsKey("default"));
        assertTrue(r.config().presets().containsKey("short"));
        assertTrue(anyIssue(r, ConfigIssue.Severity.ERROR, "stages.yml", "default"));
        assertTrue(anyIssue(r, ConfigIssue.Severity.ERROR, "profiles/a.yml", "bread"));
        assertTrue(r.config().profiles().containsKey("stew"), "profile on the valid preset is unaffected");
    }

    @Test
    void presetNotEndingAtOneHundredPercentIsRejected() throws IOException {
        write("stages.yml", """
                presets:
                  default:
                    - { id: a, until: 50%, display: "A", food: 1.0, saturation: 1.0 }
                    - { id: b, until: 91.7%, display: "B", food: 1.0, saturation: 1.0 }
                  short:
                    - { id: a, until: 100%, display: "A", food: 1.0, saturation: 1.0 }
                """);
        ConfigLoadResult r = load();
        assertFalse(r.config().presets().containsKey("default"));
        assertTrue(anyIssue(r, ConfigIssue.Severity.ERROR, "stages.yml", "default"));
    }

    @Test
    void stageMissingRequiredFieldRejectsOnlyThatPreset() throws IOException {
        write("stages.yml", """
                presets:
                  default:
                    - { id: a, display: "A", food: 1.0, saturation: 1.0 }
                  short:
                    - { id: a, until: 100%, display: "A", food: 1.0, saturation: 1.0 }
                """);
        ConfigLoadResult r = load();
        assertFalse(r.config().presets().containsKey("default"));
        assertTrue(r.config().presets().containsKey("short"));
        assertTrue(anyIssue(r, ConfigIssue.Severity.ERROR, "stages.yml", "default"));
    }

    @Test
    void missingStagesFileRejectsEveryProfileButLoadsTheRest() throws IOException {
        Files.delete(dir.resolve("stages.yml"));
        ConfigLoadResult r = load();
        assertTrue(anyIssue(r, ConfigIssue.Severity.ERROR, "stages.yml", null));
        assertTrue(r.config().profiles().isEmpty());
        assertEquals(2, r.config().rotGroups().size());
    }

    // ---- rot groups ----

    @Test
    void invalidRotGroupIsRejectedWithoutBreakingOthers() throws IOException {
        write("rot_groups.yml", """
                groups:
                  rotten_scraps:
                    item: "nexo:rotten_scraps"
                    compostable: true
                    compost_chance: 1.5
                  rotten_bowl:
                    item: "nexo:rotten_bowl"
                    empty_into: "minecraft:bowl"
                """);
        ConfigLoadResult r = load();
        assertFalse(r.config().rotGroups().containsKey("rotten_scraps"));
        assertTrue(r.config().rotGroups().containsKey("rotten_bowl"));
        assertTrue(anyIssue(r, ConfigIssue.Severity.ERROR, "rot_groups.yml", "rotten_scraps"));
        assertTrue(anyIssue(r, ConfigIssue.Severity.ERROR, "profiles/a.yml", "bread"));
        assertTrue(r.config().profiles().containsKey("stew"));
    }

    @Test
    void compostableGroupWithoutChanceIsAnError() throws IOException {
        write("rot_groups.yml", """
                groups:
                  rotten_scraps:
                    item: "nexo:rotten_scraps"
                    compostable: true
                  rotten_bowl:
                    item: "nexo:rotten_bowl"
                """);
        ConfigLoadResult r = load();
        assertTrue(anyIssue(r, ConfigIssue.Severity.ERROR, "rot_groups.yml", "rotten_scraps"));
    }

    @Test
    void missingNexoRotItemIsOnlyAWarningAndTheGroupStaysLoaded() {
        loader = new ConfigLoader(key -> key.toString().equals("nexo:rotten_scraps")
                ? ItemExistence.MISSING : ItemExistence.UNKNOWN);
        ConfigLoadResult r = load();
        assertTrue(anyIssue(r, ConfigIssue.Severity.WARNING, "rot_groups.yml", "rotten_scraps"));
        assertTrue(r.config().rotGroups().containsKey("rotten_scraps"));
        assertEquals(0, r.errorCount());
        assertEquals(Set.of("bread", "stew"), r.config().profiles().keySet());
    }

    @Test
    void missingVanillaRotItemIsStillAnErrorAndRejectsProfilesOfThatGroup() throws IOException {
        write("rot_groups.yml", """
                groups:
                  rotten_scraps:
                    item: "minecraft:rotten_fleshh"
                  rotten_bowl:
                    item: "nexo:rotten_bowl"
                    empty_into: "minecraft:bowl"
                """);
        loader = new ConfigLoader(key -> key.toString().equals("minecraft:rotten_fleshh")
                ? ItemExistence.MISSING : ItemExistence.UNKNOWN);
        ConfigLoadResult r = load();
        assertTrue(anyIssue(r, ConfigIssue.Severity.ERROR, "rot_groups.yml", "rotten_scraps"));
        assertTrue(anyIssue(r, ConfigIssue.Severity.ERROR, "profiles/a.yml", "bread"));
        assertEquals(Set.of("stew"), r.config().profiles().keySet());
    }

    // ---- profiles ----

    @Test
    void profileWithUnknownPresetFailsAloneWithFileAndId() throws IOException {
        write("profiles/a.yml", """
                bread: { items: ["minecraft:bread"], lifetime: 24h, stages: nope, rot: rotten_scraps }
                cake:  { items: ["minecraft:cake"], lifetime: 24h, stages: default, rot: rotten_scraps }
                """);
        ConfigLoadResult r = load();
        assertEquals(Set.of("cake"), r.config().profiles().keySet());
        assertTrue(anyIssue(r, ConfigIssue.Severity.ERROR, "profiles/a.yml", "bread"));
        assertEquals(1, r.errorCount());
    }

    @Test
    void profileWithUnknownRotGroupFailsAlone() throws IOException {
        write("profiles/a.yml", """
                bread: { items: ["minecraft:bread"], lifetime: 24h, stages: default, rot: nope }
                cake:  { items: ["minecraft:cake"], lifetime: 24h, stages: default, rot: rotten_scraps }
                """);
        ConfigLoadResult r = load();
        assertEquals(Set.of("cake"), r.config().profiles().keySet());
        assertTrue(anyIssue(r, ConfigIssue.Severity.ERROR, "profiles/a.yml", "bread"));
    }

    @Test
    void profileWithInvalidFieldsFailsAlone() throws IOException {
        write("profiles/a.yml", """
                no_lifetime: { items: ["minecraft:bread"], stages: default, rot: rotten_scraps }
                bad_lifetime: { items: ["minecraft:apple"], lifetime: 24, stages: default, rot: rotten_scraps }
                bad_item: { items: ["bread"], lifetime: 1h, stages: default, rot: rotten_scraps }
                no_items: { items: [], lifetime: 1h, stages: default, rot: rotten_scraps }
                bad_batch: { items: ["minecraft:cake"], lifetime: 1h, stages: default, rot: rotten_scraps, batch: x }
                scalar: 5
                good: { items: ["minecraft:cookie"], lifetime: 1h, stages: default, rot: rotten_scraps }
                """);
        ConfigLoadResult r = load();
        assertEquals(Set.of("good"), r.config().profiles().keySet());
        for (String id : List.of("no_lifetime", "bad_lifetime", "bad_item", "no_items", "bad_batch", "scalar")) {
            assertTrue(anyIssue(r, ConfigIssue.Severity.ERROR, "profiles/a.yml", id), id);
        }
    }

    @Test
    void itemKeyInTwoProfilesIsAnErrorAndTheLaterProfileIsRejected() throws IOException {
        write("profiles/b.yml", """
                toast: { items: ["minecraft:bread"], lifetime: 12h, stages: default, rot: rotten_scraps }
                """);
        ConfigLoadResult r = load();
        assertFalse(r.config().profiles().containsKey("toast"));
        assertEquals("bread", r.config().profileFor(ItemKey.parse("minecraft:bread")).orElseThrow().id());
        assertTrue(anyIssue(r, ConfigIssue.Severity.ERROR, "profiles/b.yml", "toast"));
        assertEquals(1, r.errorCount());
    }

    @Test
    void duplicateItemInsideOneProfileIsRejected() throws IOException {
        write("profiles/a.yml", """
                bread: { items: ["minecraft:bread", "minecraft:bread"], lifetime: 24h, stages: default, rot: rotten_scraps }
                """);
        assertTrue(anyIssue(load(), ConfigIssue.Severity.ERROR, "profiles/a.yml", "bread"));
    }

    @Test
    void duplicateProfileIdAcrossFilesIsAnError() throws IOException {
        write("profiles/b.yml", """
                bread: { items: ["minecraft:cookie"], lifetime: 12h, stages: default, rot: rotten_scraps }
                """);
        ConfigLoadResult r = load();
        assertTrue(anyIssue(r, ConfigIssue.Severity.ERROR, "profiles/b.yml", "bread"));
        assertEquals(List.of(ItemKey.parse("minecraft:bread")), r.config().profiles().get("bread").items());
        assertTrue(r.config().profileFor(ItemKey.parse("minecraft:cookie")).isEmpty());
    }

    @Test
    void duplicateKeyInsideOneYamlFileIsAnError() throws IOException {
        write("profiles/a.yml", """
                bread: { items: ["minecraft:bread"], lifetime: 24h, stages: default, rot: rotten_scraps }
                bread: { items: ["minecraft:cookie"], lifetime: 12h, stages: default, rot: rotten_scraps }
                """);
        ConfigLoadResult r = load();
        assertTrue(r.errorCount() >= 1);
        assertTrue(anyIssue(r, ConfigIssue.Severity.ERROR, "profiles/a.yml", null));
    }

    @Test
    void brokenYamlFileDoesNotBreakOtherProfileFiles() throws IOException {
        write("profiles/broken.yml", "bread: { items: [unclosed\n  : : :\n");
        write("profiles/b.yml", """
                cookie: { items: ["minecraft:cookie"], lifetime: 12h, stages: default, rot: rotten_scraps }
                """);
        ConfigLoadResult r = load();
        assertTrue(anyIssue(r, ConfigIssue.Severity.ERROR, "profiles/broken.yml", null));
        assertEquals(Set.of("bread", "stew", "cookie"), r.config().profiles().keySet());
    }

    @Test
    void emptyProfileFileIsHarmless() throws IOException {
        write("profiles/empty.yml", "# nothing here\n");
        ConfigLoadResult r = load();
        assertEquals(List.of(), r.issues());
    }

    @Test
    void nonYamlFilesInProfilesFolderAreIgnored() throws IOException {
        write("profiles/notes.txt", "hello");
        assertEquals(List.of(), load().issues());
    }

    @Test
    void profileFilesAreReadInFileNameOrder() throws IOException {
        write("profiles/z.yml", """
                toast: { items: ["minecraft:bread"], lifetime: 12h, stages: default, rot: rotten_scraps }
                """);
        write("profiles/0.yml", """
                toast: { items: ["minecraft:bread"], lifetime: 6h, stages: default, rot: rotten_scraps }
                """);
        ConfigLoadResult r = load();
        // 0.yml comes first, so "toast" from 0.yml owns minecraft:bread and a.yml's bread is the one rejected
        assertEquals("toast", r.config().profileFor(ItemKey.parse("minecraft:bread")).orElseThrow().id());
        assertEquals(Duration.ofHours(6), r.config().profiles().get("toast").lifetime());
    }

    @Test
    void missingProfilesFolderWarns() throws IOException {
        Files.delete(dir.resolve("profiles/a.yml"));
        Files.delete(dir.resolve("profiles"));
        ConfigLoadResult r = load();
        assertTrue(r.config().profiles().isEmpty());
        assertTrue(anyIssue(r, ConfigIssue.Severity.WARNING, "profiles", null));
    }

    // ---- item existence ----

    @Test
    void nexoKeysAreAcceptedWhileExistenceIsUnknown() throws IOException {
        write("profiles/b.yml", """
                custom: { items: ["nexo:custom_bread"], lifetime: 12h, stages: default, rot: rotten_scraps }
                """);
        ConfigLoadResult r = load();
        assertEquals(List.of(), r.issues());
        assertTrue(r.config().profileFor(ItemKey.parse("nexo:custom_bread")).isPresent());
    }

    @Test
    void checkerCanRejectMissingItems() throws IOException {
        write("profiles/b.yml", """
                custom: { items: ["nexo:custom_bread"], lifetime: 12h, stages: default, rot: rotten_scraps }
                typo:   { items: ["minecraft:bred"], lifetime: 12h, stages: default, rot: rotten_scraps }
                """);
        loader = new ConfigLoader(key -> key.toString().equals("nexo:custom_bread")
                || key.toString().equals("minecraft:bred") ? ItemExistence.MISSING : ItemExistence.EXISTS);
        ConfigLoadResult r = load();
        assertEquals(Set.of("bread", "stew"), r.config().profiles().keySet());
        assertTrue(anyIssue(r, ConfigIssue.Severity.ERROR, "profiles/b.yml", "custom"));
        assertTrue(anyIssue(r, ConfigIssue.Severity.ERROR, "profiles/b.yml", "typo"));
    }

    @Test
    void reloadingWithANewCheckerRevalidatesNexoKeys() throws IOException {
        write("profiles/b.yml", """
                custom: { items: ["nexo:custom_bread"], lifetime: 12h, stages: default, rot: rotten_scraps }
                """);
        assertTrue(load().config().profiles().containsKey("custom"));
        // simulates NexoItemsLoadedEvent: same files, a checker that now knows the answer
        loader = new ConfigLoader(key -> key.id().equals("custom_bread") ? ItemExistence.MISSING : ItemExistence.UNKNOWN);
        assertFalse(load().config().profiles().containsKey("custom"));
    }

    @Test
    void issueTextNamesFileAndEntry() throws IOException {
        write("profiles/a.yml", """
                bread: { items: ["minecraft:bread"], lifetime: 24h, stages: nope, rot: rotten_scraps }
                """);
        ConfigIssue issue = load().issues().get(0);
        assertTrue(issue.format().contains("profiles/a.yml"), issue.format());
        assertTrue(issue.format().contains("bread"), issue.format());
    }
}
