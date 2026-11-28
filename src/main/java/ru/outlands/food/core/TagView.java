package ru.outlands.food.core;

/**
 * Read-only view of the plugin's own keys on an item, so that {@link PdcCodec} does not depend on Bukkit.
 *
 * <p>Every getter returns {@code null} when the key is absent and may throw {@link IllegalArgumentException} when the
 * stored value has another type (like a real persistent data container).
 */
public interface TagView {

    /** Int value of a key. */
    Integer getInt(String key);

    /** Long value of a key. */
    Long getLong(String key);

    /** Double value of a key. */
    Double getDouble(String key);

    /** String value of a key. */
    String getString(String key);
}
