package ru.outlands.food.config;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Collects {@link ConfigIssue}s while the readers work. */
final class Issues {

    private final List<ConfigIssue> list = new ArrayList<>();

    void error(String file, String entry, String message) {
        list.add(new ConfigIssue(ConfigIssue.Severity.ERROR, file, entry, message));
    }

    void warning(String file, String entry, String message) {
        list.add(new ConfigIssue(ConfigIssue.Severity.WARNING, file, entry, message));
    }

    /** A sink for warnings found deep inside a reader, bound to one file and entry. */
    Consumer<String> warner(String file, String entry) {
        return message -> warning(file, entry, message);
    }

    List<ConfigIssue> all() {
        return list;
    }
}
