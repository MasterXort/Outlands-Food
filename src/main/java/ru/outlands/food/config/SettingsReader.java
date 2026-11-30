package ru.outlands.food.config;

import java.time.Duration;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import ru.outlands.food.config.model.LogLevel;
import ru.outlands.food.config.model.Settings;

/**
 * Reads {@code config.yml}. Each bad field is reported as an error and replaced by its default, so one typo does not
 * stop the plugin from loading.
 */
final class SettingsReader {

    static final String FILE = "config.yml";
    private static final Set<String> SECTIONS = Set.of("settings", "debug", "shopkeepers");

    private SettingsReader() {
    }

    /** Settings used when {@code config.yml} is missing or unreadable. */
    static Settings read(Optional<YamlConfiguration> yaml, Issues issues) {
        Settings defaults = Settings.defaults();
        if (yaml.isEmpty()) {
            return defaults;
        }
        YamlConfiguration cfg = yaml.get();
        for (String key : cfg.getKeys(false)) {
            if (!SECTIONS.contains(key)) {
                issues.warning(FILE, null, "unknown section '" + key + "' is ignored");
            }
        }
        Fields settings = section(cfg, "settings", issues);
        Fields debug = section(cfg, "debug", issues);
        Fields shopkeepers = section(cfg, "shopkeepers", issues);

        Duration batch = value(issues, defaults.batch(),
                () -> settings.optional("batch", DurationParser::parse));
        Duration scanInterval = value(issues, defaults.scanInterval(),
                () -> settings.optional("scan_interval", DurationParser::parse));
        double timeScale = value(issues, defaults.timeScale(),
                () -> debug.optionalNumber("time_scale")
                        .map(v -> debug.wrap("time_scale", () -> Settings.requireTimeScale(v))));
        LogLevel logLevel = value(issues, defaults.logLevel(),
                () -> debug.optional("log_level", LogLevel::parse));
        Set<String> refuseStages = value(issues, defaults.refuseStages(),
                () -> shopkeepers.optionalList("refuse_stages").map(SettingsReader::stageIds));
        settings.warnUnknownKeys();
        debug.warnUnknownKeys();
        shopkeepers.warnUnknownKeys();

        if (timeScale != 1.0) {
            issues.warning(FILE, null, "debug.time_scale is " + timeScale
                    + ": spoilage is sped up. Use on TEST servers only; on a live server it shifts the spoilage of"
                    + " every item");
        }
        return new Settings(batch, scanInterval, timeScale, logLevel, refuseStages);
    }

    private static Set<String> stageIds(List<?> list) {
        Set<String> ids = new LinkedHashSet<>();
        for (Object item : list) {
            if (!(item instanceof String id) || id.isBlank()) {
                throw new ConfigException("shopkeepers.refuse_stages must be a list of stage ids, got '" + item + "'");
            }
            ids.add(id.trim());
        }
        return ids;
    }

    private static Fields section(YamlConfiguration cfg, String name, Issues issues) {
        Object value = cfg.get(name);
        Map<String, Object> values = Map.of();
        if (value instanceof ConfigurationSection s) {
            values = s.getValues(false);
        } else if (value != null) {
            issues.error(FILE, null, "'" + name + "' must be a section, defaults are used");
        }
        return new Fields(values, name, issues.warner(FILE, null));
    }

    private static <T> T value(Issues issues, T fallback, Supplier<Optional<T>> reader) {
        try {
            return reader.get().orElse(fallback);
        } catch (ConfigException e) {
            issues.error(FILE, null, e.getMessage() + " (default " + fallback + " is used)");
            return fallback;
        }
    }
}
