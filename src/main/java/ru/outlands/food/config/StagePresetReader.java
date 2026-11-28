package ru.outlands.food.config;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import ru.outlands.food.config.model.Stage;
import ru.outlands.food.config.model.StageEffect;
import ru.outlands.food.config.model.StagePreset;

/** Reads {@code stages.yml}. A broken preset is reported and skipped; the others still load. */
final class StagePresetReader {

    static final String FILE = "stages.yml";

    private StagePresetReader() {
    }

    static Map<String, StagePreset> read(Optional<YamlConfiguration> yaml, EffectTypeChecker effects, Issues issues) {
        Map<String, StagePreset> presets = new LinkedHashMap<>();
        if (yaml.isEmpty()) {
            return presets;
        }
        YamlConfiguration cfg = yaml.get();
        for (String key : cfg.getKeys(false)) {
            if (!key.equals("presets")) {
                issues.warning(FILE, null, "unknown section '" + key + "' is ignored");
            }
        }
        if (!(cfg.get("presets") instanceof ConfigurationSection section)) {
            issues.error(FILE, null, "section 'presets' is missing, so no stage preset is available");
            return presets;
        }
        for (String id : section.getKeys(false)) {
            try {
                presets.put(id, readPreset(id, section.get(id), effects, issues));
            } catch (ConfigException e) {
                issues.error(FILE, id, e.getMessage());
            }
        }
        return presets;
    }

    private static StagePreset readPreset(String id, Object value, EffectTypeChecker effects, Issues issues) {
        if (!(value instanceof List<?> list)) {
            throw new ConfigException("a preset must be a list of stages");
        }
        List<Stage> stages = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) {
            if (!(list.get(i) instanceof Map<?, ?> map)) {
                throw new ConfigException("stage #" + (i + 1) + " must be a mapping (id, until, display, ...)");
            }
            stages.add(readStage(map, "stage #" + (i + 1), effects, issues.warner(FILE, id)));
        }
        return new StagePreset(id, stages);
    }

    private static Stage readStage(Map<?, ?> map, String where, EffectTypeChecker checker,
                                   java.util.function.Consumer<String> warn) {
        Fields f = new Fields(map, where, warn);
        String id = f.requireText("id");
        String label = "stage '" + id + "'";
        int until = f.require("until", text -> {
            PercentParser.Percent percent = PercentParser.parse(text);
            if (percent.rounded()) {
                warn.accept(label + ": until '" + text.strip() + "' has more than one decimal digit, rounded to "
                        + PercentParser.format(percent.permille()));
            }
            return percent.permille();
        });
        String display = f.requireText("display");
        double food = f.requireNumber("food");
        double saturation = f.requireNumber("saturation");
        List<StageEffect> effects = new ArrayList<>();
        List<?> rawEffects = f.optionalList("effects").orElse(List.of());
        for (int i = 0; i < rawEffects.size(); i++) {
            if (!(rawEffects.get(i) instanceof Map<?, ?> effectMap)) {
                throw new ConfigException(label + ": effect #" + (i + 1) + " must be a mapping");
            }
            effects.add(readEffect(effectMap, label + " effect #" + (i + 1), checker, warn));
        }
        f.warnUnknownKeys();
        return new Stage(id, until, display, food, saturation, effects);
    }

    private static StageEffect readEffect(Map<?, ?> map, String where, EffectTypeChecker checker,
                                          java.util.function.Consumer<String> warn) {
        Fields f = new Fields(map, where, warn);
        String type = f.requireText("type");
        int level = f.requireInt("level");
        Duration duration = f.require("duration", DurationParser::parse);
        // The spec says the chance is 100% for now ([TBD] in section 19), so an absent value means 1.0.
        double probability = f.optionalNumber("probability").orElse(1.0);
        f.warnUnknownKeys();
        StageEffect effect = new StageEffect(type, level, duration, probability);
        if (!checker.exists(type)) {
            throw new ConfigException(where + ": effect type '" + type + "' does not exist");
        }
        return effect;
    }
}
