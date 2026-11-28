package ru.outlands.food.service;

import io.papermc.paper.persistence.PersistentDataContainerView;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import ru.outlands.food.core.TagStore;

/**
 * {@link TagStore} over Paper's persistent data. Built on a read-only {@link PersistentDataContainerView} it only
 * reads (item stacks hand out such a view without cloning the item meta); built on a {@link PersistentDataContainer}
 * it also writes.
 */
final class BukkitTags implements TagStore {

    private final TagKeys keys;
    private final PersistentDataContainerView view;
    private final PersistentDataContainer writable;

    private BukkitTags(TagKeys keys, PersistentDataContainerView view, PersistentDataContainer writable) {
        this.keys = keys;
        this.view = view;
        this.writable = writable;
    }

    static BukkitTags readOnly(TagKeys keys, PersistentDataContainerView view) {
        return new BukkitTags(keys, view, null);
    }

    static BukkitTags writable(TagKeys keys, PersistentDataContainer container) {
        return new BukkitTags(keys, container, container);
    }

    @Override
    public Integer getInt(String key) {
        return view.get(keys.key(key), PersistentDataType.INTEGER);
    }

    @Override
    public Long getLong(String key) {
        return view.get(keys.key(key), PersistentDataType.LONG);
    }

    @Override
    public Double getDouble(String key) {
        return view.get(keys.key(key), PersistentDataType.DOUBLE);
    }

    @Override
    public String getString(String key) {
        return view.get(keys.key(key), PersistentDataType.STRING);
    }

    @Override
    public void setInt(String key, int value) {
        container().set(keys.key(key), PersistentDataType.INTEGER, value);
    }

    @Override
    public void setLong(String key, long value) {
        container().set(keys.key(key), PersistentDataType.LONG, value);
    }

    @Override
    public void setDouble(String key, double value) {
        container().set(keys.key(key), PersistentDataType.DOUBLE, value);
    }

    @Override
    public void setString(String key, String value) {
        container().set(keys.key(key), PersistentDataType.STRING, value);
    }

    @Override
    public void remove(String key) {
        container().remove(keys.key(key));
    }

    private PersistentDataContainer container() {
        if (writable == null) {
            throw new IllegalStateException("tags were opened read-only");
        }
        return writable;
    }
}
