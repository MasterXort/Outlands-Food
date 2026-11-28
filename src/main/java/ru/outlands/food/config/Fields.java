package ru.outlands.food.config;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Typed access to one YAML mapping. Every problem becomes a {@link ConfigException} that names the field. Keys that
 * were never read are reported as warnings by {@link #warnUnknownKeys()}, which catches typos.
 */
final class Fields {

    private final Map<?, ?> map;
    private final String where;
    private final Consumer<String> warn;
    private final Set<String> read = new HashSet<>();

    /**
     * @param map   the mapping
     * @param where prefix for messages such as {@code stage #2}; empty for none
     * @param warn  receives warnings
     */
    Fields(Map<?, ?> map, String where, Consumer<String> warn) {
        this.map = map;
        this.where = where;
        this.warn = warn;
    }

    private ConfigException error(String message) {
        return new ConfigException(where.isEmpty() ? message : where + ": " + message);
    }

    private Object raw(String key) {
        read.add(key);
        return map.get(key);
    }

    /** Required scalar (string or number) as text. */
    String requireText(String key) {
        return optionalText(key).orElseThrow(() -> error("missing required field '" + key + "'"));
    }

    /** Optional scalar (string or number) as text. */
    Optional<String> optionalText(String key) {
        Object value = raw(key);
        if (value == null) {
            return Optional.empty();
        }
        if (value instanceof String || value instanceof Number) {
            return Optional.of(value.toString());
        }
        throw error("field '" + key + "' must be a text or a number");
    }

    /** Required finite number. */
    double requireNumber(String key) {
        return optionalNumber(key).orElseThrow(() -> error("missing required field '" + key + "'"));
    }

    /** Optional finite number. */
    Optional<Double> optionalNumber(String key) {
        Object value = raw(key);
        if (value == null) {
            return Optional.empty();
        }
        if (value instanceof Number n && Double.isFinite(n.doubleValue())) {
            return Optional.of(n.doubleValue());
        }
        throw error("field '" + key + "' must be a number");
    }

    /** Required whole number. */
    int requireInt(String key) {
        double value = requireNumber(key);
        if (value != Math.rint(value) || Math.abs(value) > Integer.MAX_VALUE) {
            throw error("field '" + key + "' must be a whole number");
        }
        return (int) value;
    }

    /** Optional boolean. */
    Optional<Boolean> optionalBoolean(String key) {
        Object value = raw(key);
        if (value == null) {
            return Optional.empty();
        }
        if (value instanceof Boolean b) {
            return Optional.of(b);
        }
        throw error("field '" + key + "' must be true or false");
    }

    /** Required list. */
    List<?> requireList(String key) {
        return optionalList(key).orElseThrow(() -> error("missing required field '" + key + "'"));
    }

    /** Optional list. */
    Optional<List<?>> optionalList(String key) {
        Object value = raw(key);
        if (value == null) {
            return Optional.empty();
        }
        if (value instanceof List<?> list) {
            return Optional.of(list);
        }
        throw error("field '" + key + "' must be a list");
    }

    /** Required text parsed by {@code parser}. */
    <T> T require(String key, Function<String, T> parser) {
        String text = requireText(key);
        return wrap(key, () -> parser.apply(text));
    }

    /** Optional text parsed by {@code parser}. */
    <T> Optional<T> optional(String key, Function<String, T> parser) {
        return optionalText(key).map(text -> wrap(key, () -> parser.apply(text)));
    }

    /** Runs a parser or check and prefixes its error with the field name. */
    <T> T wrap(String key, Supplier<T> parser) {
        try {
            return parser.get();
        } catch (ConfigException e) {
            throw error("field '" + key + "': " + e.getMessage());
        }
    }

    /** Warns about every key that was never read. Call after all fields are read. */
    void warnUnknownKeys() {
        for (Object key : map.keySet()) {
            if (!read.contains(String.valueOf(key))) {
                warn.accept((where.isEmpty() ? "" : where + ": ") + "unknown field '" + key + "' is ignored");
            }
        }
    }
}
