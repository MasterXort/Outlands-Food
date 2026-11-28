package ru.outlands.food.core;

import java.util.HashMap;
import java.util.Map;

/** Test double for {@link TagStore}: a plain map that, like real PDC, rejects a read with the wrong type. */
final class MapTags implements TagStore {

    final Map<String, Object> values = new HashMap<>();

    @Override
    public Integer getInt(String key) {
        return get(key, Integer.class);
    }

    @Override
    public Long getLong(String key) {
        return get(key, Long.class);
    }

    @Override
    public Double getDouble(String key) {
        return get(key, Double.class);
    }

    @Override
    public String getString(String key) {
        return get(key, String.class);
    }

    @Override
    public void setInt(String key, int value) {
        values.put(key, value);
    }

    @Override
    public void setLong(String key, long value) {
        values.put(key, value);
    }

    @Override
    public void setDouble(String key, double value) {
        values.put(key, value);
    }

    @Override
    public void setString(String key, String value) {
        values.put(key, value);
    }

    @Override
    public void remove(String key) {
        values.remove(key);
    }

    private <T> T get(String key, Class<T> type) {
        Object value = values.get(key);
        if (value == null) {
            return null;
        }
        if (!type.isInstance(value)) {
            throw new IllegalArgumentException(key + " is not a " + type.getSimpleName());
        }
        return type.cast(value);
    }
}
