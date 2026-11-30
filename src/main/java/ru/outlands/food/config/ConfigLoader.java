package ru.outlands.food.config;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import org.bukkit.configuration.file.YamlConfiguration;
import ru.outlands.food.config.model.ItemKey;
import ru.outlands.food.config.model.Profile;
import ru.outlands.food.config.model.RotGroup;
import ru.outlands.food.config.model.Settings;
import ru.outlands.food.config.model.StagePreset;

/**
 * Loads and validates {@code config.yml}, {@code stages.yml}, {@code rot_groups.yml} and {@code profiles/*.yml}
 * (spec section 11).
 *
 * <p>Loading never throws because of bad config content: an invalid entry is reported in
 * {@link ConfigLoadResult#issues()} and skipped, and everything else still loads. Profile files are read in file-name
 * order. When two profiles claim the same item key (or id), the first one wins and the later one is rejected.
 *
 * <p>Existence of items is delegated to the {@link ItemKeyChecker}. To re-check Nexo ids once Nexo has loaded its
 * items, call {@link #load} again with a Nexo-aware checker.
 */
public final class ConfigLoader {

    /** Files shipped in the jar and copied to the plugin folder on first start, relative to the folder. */
    public static final List<String> DEFAULT_RESOURCES = List.of(
            "config.yml",
            "stages.yml",
            "rot_groups.yml",
            "messages.yml",
            "profiles/meat.yml",
            "profiles/fish.yml",
            "profiles/produce.yml",
            "profiles/baked.yml",
            "profiles/soups.yml");

    private static final String PROFILES_DIR = "profiles";

    private final ItemKeyChecker checker;
    private final EffectTypeChecker effectChecker;

    /**
     * Creates a loader that accepts every well-formed effect type.
     *
     * @param checker decides whether item keys exist; {@link ItemKeyChecker#formatOnly()} checks nothing
     */
    public ConfigLoader(ItemKeyChecker checker) {
        this(checker, EffectTypeChecker.formatOnly());
    }

    /**
     * Creates a loader.
     *
     * @param checker       decides whether item keys exist; {@link ItemKeyChecker#formatOnly()} checks nothing
     * @param effectChecker decides whether effect types of stages exist; an unknown type rejects its preset
     */
    public ConfigLoader(ItemKeyChecker checker, EffectTypeChecker effectChecker) {
        this.checker = checker;
        this.effectChecker = effectChecker;
    }

    /**
     * Loads all configs from the plugin folder.
     *
     * @param pluginFolder the plugin's data folder
     * @return the valid part of the configs and all problems found
     */
    public ConfigLoadResult load(Path pluginFolder) {
        Issues issues = new Issues();
        Settings settings = SettingsReader.read(
                YamlFiles.read(pluginFolder, SettingsReader.FILE, ConfigIssue.Severity.WARNING, issues), issues);
        Map<String, StagePreset> presets = StagePresetReader.read(
                YamlFiles.read(pluginFolder, StagePresetReader.FILE, ConfigIssue.Severity.ERROR, issues), effectChecker,
                issues);
        Map<String, RotGroup> rotGroups = RotGroupReader.read(
                YamlFiles.read(pluginFolder, RotGroupReader.FILE, ConfigIssue.Severity.ERROR, issues), checker,
                issues);

        warnUnknownRefusedStages(settings, presets, issues);

        ProfileReader reader = new ProfileReader(presets, rotGroups, checker, settings.batch());
        Map<String, Profile> profiles = new LinkedHashMap<>();
        Map<ItemKey, Profile> byItem = new LinkedHashMap<>();
        Map<String, String> profileFiles = new HashMap<>();
        for (String file : profileFiles(pluginFolder, issues)) {
            readProfileFile(pluginFolder, file, reader, issues, profiles, byItem, profileFiles);
        }
        return new ConfigLoadResult(new FoodConfig(settings, presets, rotGroups, profiles, byItem), issues.all());
    }

    private static void warnUnknownRefusedStages(Settings settings, Map<String, StagePreset> presets, Issues issues) {
        if (settings.refuseStages().equals(Settings.DEFAULT_REFUSE_STAGES)) {
            return; // the default: a preset set without 'spoiled' stays quiet
        }
        for (String id : settings.refuseStages()) {
            boolean known = presets.values().stream()
                    .anyMatch(preset -> preset.stages().stream().anyMatch(stage -> stage.id().equals(id)));
            if (!known) {
                issues.warning(SettingsReader.FILE, null, "shopkeepers.refuse_stages: no preset in stages.yml has a stage '"
                        + id + "', it refuses nothing");
            }
        }
    }

    private void readProfileFile(Path folder, String file, ProfileReader reader, Issues issues,
                                 Map<String, Profile> profiles, Map<ItemKey, Profile> byItem,
                                 Map<String, String> profileFiles) {
        Optional<YamlConfiguration> yaml = YamlFiles.read(folder, file, ConfigIssue.Severity.ERROR, issues);
        if (yaml.isEmpty()) {
            return;
        }
        for (String id : yaml.get().getKeys(false)) {
            try {
                Profile profile = reader.read(id, yaml.get().get(id), issues.warner(file, id));
                register(profile, file, profiles, byItem, profileFiles);
            } catch (ConfigException e) {
                issues.error(file, id, e.getMessage());
            }
        }
    }

    /** Adds a profile unless its id or one of its item keys is already taken. */
    private static void register(Profile profile, String file, Map<String, Profile> profiles,
                                 Map<ItemKey, Profile> byItem, Map<String, String> profileFiles) {
        if (profiles.containsKey(profile.id())) {
            throw new ConfigException("profile id '" + profile.id() + "' is already defined in "
                    + profileFiles.get(profile.id()));
        }
        List<String> conflicts = new ArrayList<>();
        for (ItemKey key : profile.items()) {
            Profile owner = byItem.get(key);
            if (owner != null) {
                conflicts.add("'" + key + "' already belongs to profile '" + owner.id() + "' ("
                        + profileFiles.get(owner.id()) + ")");
            }
        }
        if (!conflicts.isEmpty()) {
            throw new ConfigException("an item can be in one profile only: " + String.join("; ", conflicts));
        }
        profiles.put(profile.id(), profile);
        profileFiles.put(profile.id(), file);
        profile.items().forEach(key -> byItem.put(key, profile));
    }

    /** Names (relative, forward slashes) of {@code profiles/*.yml}, sorted. */
    private static List<String> profileFiles(Path folder, Issues issues) {
        Path dir = folder.resolve(PROFILES_DIR);
        if (!Files.isDirectory(dir)) {
            issues.warning(PROFILES_DIR, null, "folder is missing, so no food spoils");
            return List.of();
        }
        try (Stream<Path> files = Files.list(dir)) {
            return files
                    .filter(Files::isRegularFile)
                    .map(p -> p.getFileName().toString())
                    .filter(name -> name.endsWith(".yml") || name.endsWith(".yaml"))
                    .sorted()
                    .map(name -> PROFILES_DIR + "/" + name)
                    .toList();
        } catch (IOException e) {
            issues.error(PROFILES_DIR, null, "cannot list folder: " + e.getMessage());
            return List.of();
        }
    }
}
