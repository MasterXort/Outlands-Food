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
        checkExisting(checker, item, "item", id, issues);
        emptyInto.ifPresent(key -> checkExisting(checker, key, "empty_into", id, issues));
        return group;
    }

    /**
     * A missing vanilla item is a typo: the group is rejected. A missing Nexo item is only a warning: the group
     * stays loaded and the rot item is substituted at runtime (owner decision, first-run review).
     */
    private static void checkExisting(ItemKeyChecker checker, ItemKey key, String field, String id, Issues issues) {
        if (checker.check(key) != ItemExistence.MISSING) {
            return;
        }
        String message = field + " '" + key + "' does not exist";
        if (key.namespace() != ItemKey.Namespace.NEXO) {
            throw new ConfigException(message);
        }
        String effect = field.equals("item")
                ? "the group stays loaded, rot is substituted with minecraft:rotten_flesh"
                : "the group stays loaded, nothing is taken when this item cannot be built";
        issues.warning(FILE, id, message + ": " + effect);
    }
}
