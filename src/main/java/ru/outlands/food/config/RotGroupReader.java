package ru.outlands.food.config;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import ru.outlands.food.config.model.ItemKey;
import ru.outlands.food.config.model.RotGroup;

/** Reads {@code rot_groups.yml}. A broken group is reported and skipped; profiles using it then fail. */
final class RotGroupReader {

    static final String FILE = "rot_groups.yml";

    private RotGroupReader() {
    }

    static Map<String, RotGroup> read(Optional<YamlConfiguration> yaml, ItemKeyChecker checker, Issues issues) {
        Map<String, RotGroup> groups = new LinkedHashMap<>();
        if (yaml.isEmpty()) {
            return groups;
        }
        YamlConfiguration cfg = yaml.get();
        for (String key : cfg.getKeys(false)) {
            if (!key.equals("groups")) {
                issues.warning(FILE, null, "unknown section '" + key + "' is ignored");
            }
        }
        if (!(cfg.get("groups") instanceof ConfigurationSection section)) {
            issues.error(FILE, null, "section 'groups' is missing, so no rot group is available");
            return groups;
        }
        for (String id : section.getKeys(false)) {
            try {
                if (!(section.get(id) instanceof ConfigurationSection body)) {
                    throw new ConfigException("a rot group must be a mapping (item, empty_into, compostable, ...)");
                }
                groups.put(id, readGroup(id, body, checker, issues));
            } catch (ConfigException e) {
                issues.error(FILE, id, e.getMessage());
            }
        }
        return groups;
    }

    private static RotGroup readGroup(String id, ConfigurationSection body, ItemKeyChecker checker, Issues issues) {
        Fields f = new Fields(body.getValues(false), "", issues.warner(FILE, id));
        ItemKey item = f.require("item", ItemKey::parse);
        Optional<ItemKey> emptyInto = f.optional("empty_into", ItemKey::parse);
        boolean compostable = f.optionalBoolean("compostable").orElse(false);
        Optional<Double> chance = f.optionalNumber("compost_chance");
        f.warnUnknownKeys();
        if (compostable && chance.isEmpty()) {
            throw new ConfigException("compost_chance is required when compostable is true");
        }
        RotGroup group = new RotGroup(id, item, emptyInto, compostable, chance.orElse(0.0));
        requireExisting(checker, item, "item");
        emptyInto.ifPresent(key -> requireExisting(checker, key, "empty_into"));
        return group;
    }

    private static void requireExisting(ItemKeyChecker checker, ItemKey key, String field) {
        if (checker.check(key) == ItemExistence.MISSING) {
            throw new ConfigException(field + " '" + key + "' does not exist");
        }
    }
}
