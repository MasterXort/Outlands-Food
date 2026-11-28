package ru.outlands.food.config.model;

import java.util.regex.Pattern;
import ru.outlands.food.config.ConfigException;

/**
 * Identity of an item in the configs: {@code minecraft:<id>} or {@code nexo:<id>}.
 *
 * <p>Only the format is checked here. Whether the item really exists is decided by an
 * {@link ru.outlands.food.config.ItemKeyChecker}.
 *
 * @param namespace item source
 * @param id        id inside the namespace
 */
public record ItemKey(Namespace namespace, String id) {

    /** Item source. */
    public enum Namespace {
        /** Vanilla item, id is the lower-case material name. */
        MINECRAFT("minecraft"),
        /** Nexo custom item. */
        NEXO("nexo");

        private final String prefix;

        Namespace(String prefix) {
            this.prefix = prefix;
        }

        /** Text prefix before the colon. */
        public String prefix() {
            return prefix;
        }
    }

    private static final Pattern MINECRAFT_ID = Pattern.compile("[a-z0-9_./-]+");
    // Nexo ids are not documented to be lower-case only, so the format check is lenient for them.
    private static final Pattern NEXO_ID = Pattern.compile("[A-Za-z0-9_./-]+");

    /**
     * Parses {@code minecraft:<id>} or {@code nexo:<id>}.
     *
     * @param text text from the config; a missing namespace is an error
     * @return the key
     * @throws ConfigException if the format is wrong
     */
    public static ItemKey parse(String text) {
        if (text == null || text.isBlank()) {
            throw new ConfigException("item key is empty (expected minecraft:<id> or nexo:<id>)");
        }
        String trimmed = text.strip();
        int colon = trimmed.indexOf(':');
        if (colon < 0) {
            throw new ConfigException("item key '" + trimmed + "' has no namespace (expected minecraft:<id> or nexo:<id>)");
        }
        String prefix = trimmed.substring(0, colon);
        String id = trimmed.substring(colon + 1);
        Namespace namespace = switch (prefix) {
            case "minecraft" -> Namespace.MINECRAFT;
            case "nexo" -> Namespace.NEXO;
            default -> throw new ConfigException("item key '" + trimmed + "' has unknown namespace '" + prefix
                    + "' (expected minecraft or nexo)");
        };
        Pattern allowed = namespace == Namespace.MINECRAFT ? MINECRAFT_ID : NEXO_ID;
        if (!allowed.matcher(id).matches()) {
            throw new ConfigException("item key '" + trimmed + "' has an invalid id part");
        }
        return new ItemKey(namespace, id);
    }

    @Override
    public String toString() {
        return namespace.prefix() + ":" + id;
    }
}
