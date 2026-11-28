package ru.outlands.food.core;

/** What {@link PdcCodec#read} found on an item. */
public sealed interface TagState {

    /** The item has no mark of ours. */
    record Absent() implements TagState {
    }

    /** A valid mark. */
    record Present(SpoilData data) implements TagState {
    }

    /** A mark written by a newer plugin version: it must be neither interpreted nor overwritten. */
    record Unsupported(int version) implements TagState {
    }

    /** Our version key is there, but the rest is missing or has the wrong type. */
    record Corrupt(String reason) implements TagState {
    }
}
