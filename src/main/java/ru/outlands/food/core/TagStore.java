package ru.outlands.food.core;

/** Writable {@link TagView}. */
public interface TagStore extends TagView {

    /** Stores an int. */
    void setInt(String key, int value);

    /** Stores a long. */
    void setLong(String key, long value);

    /** Stores a double. */
    void setDouble(String key, double value);

    /** Stores a string. */
    void setString(String key, String value);

    /** Removes a key; no-op when absent. */
    void remove(String key);
}
