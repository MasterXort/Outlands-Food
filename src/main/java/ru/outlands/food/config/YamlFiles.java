package ru.outlands.food.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;
import org.yaml.snakeyaml.error.YAMLException;

/** Reads YAML files into Bukkit's {@link YamlConfiguration}, which works without a running server. */
final class YamlFiles {

    private YamlFiles() {
    }

    /**
     * Reads one file.
     *
     * @param root            plugin folder
     * @param name            file name relative to {@code root}, with forward slashes (used in issues)
     * @param missingSeverity how to report a missing file
     * @param issues          receives problems
     * @return the parsed file, or empty if it is missing or not valid YAML (already reported)
     */
    static Optional<YamlConfiguration> read(Path root, String name, ConfigIssue.Severity missingSeverity,
                                            Issues issues) {
        Path file = root.resolve(name);
        if (!Files.isRegularFile(file)) {
            String message = "file is missing";
            if (missingSeverity == ConfigIssue.Severity.ERROR) {
                issues.error(name, null, message);
            } else {
                issues.warning(name, null, message + ", built-in defaults are used");
            }
            return Optional.empty();
        }
        String text;
        try {
            text = Files.readString(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            issues.error(name, null, "cannot read file: " + e.getMessage());
            return Optional.empty();
        }
        return parse(text, name, issues);
    }

    /** Parses YAML text; problems are reported against {@code name}. */
    static Optional<YamlConfiguration> parse(String text, String name, Issues issues) {
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            rejectDuplicateKeys(text);
            yaml.loadFromString(text);
        } catch (InvalidConfigurationException | YAMLException e) {
            issues.error(name, null, "invalid YAML: " + firstLine(e.getMessage()));
            return Optional.empty();
        }
        return Optional.of(yaml);
    }

    /**
     * Bukkit's loader silently keeps the last of two equal keys, which would make a duplicated profile id vanish
     * without a trace. SnakeYAML itself can refuse duplicates, so parse once with that switched on.
     */
    private static void rejectDuplicateKeys(String text) {
        LoaderOptions options = new LoaderOptions();
        options.setAllowDuplicateKeys(false);
        new Yaml(new SafeConstructor(options)).load(text);
    }

    private static String firstLine(String message) {
        if (message == null) {
            return "unknown error";
        }
        int newline = message.indexOf('\n');
        return newline < 0 ? message : message.substring(0, newline);
    }
}
