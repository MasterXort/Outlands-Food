package ru.outlands.food.command;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.configuration.ConfigurationSection;

/**
 * The texts of {@code messages.yml} (spec 11.8): English keys, MiniMessage values. A value is one line or a list of
 * lines; nested sections are addressed with a dot ({@code errors.not_food}).
 *
 * <p>A key that is missing from the admin's file falls back to the text shipped in the jar, so a newer plugin version
 * never shows blanks; {@link #missingKeys()} lists those keys for the log. Immutable: reload builds a new instance.
 */
public final class Messages {

    private static final MiniMessage MINI = MiniMessage.miniMessage();

    private final Map<String, List<String>> texts;
    private final List<String> missing;

    private Messages(Map<String, List<String>> texts, List<String> missing) {
        this.texts = texts;
        this.missing = missing;
    }

    /**
     * Builds the messages.
     *
     * @param file     the admin's {@code messages.yml}
     * @param defaults the {@code messages.yml} shipped in the jar
     * @return the messages: the file's text where it has the key, the shipped text otherwise
     */
    public static Messages load(ConfigurationSection file, ConfigurationSection defaults) {
        Map<String, List<String>> own = read(file);
        Map<String, List<String>> texts = new LinkedHashMap<>(read(defaults));
        List<String> missing = new ArrayList<>();
        for (String key : texts.keySet()) {
            if (!own.containsKey(key)) {
                missing.add(key);
            }
        }
        texts.putAll(own);
        return new Messages(Map.copyOf(texts), List.copyOf(missing));
    }

    /** Keys the admin's file lacks (their shipped text is used). */
    public List<String> missingKeys() {
        return missing;
    }

    /**
     * Renders a message.
     *
     * @param key       message key
     * @param resolvers placeholders; use {@code Placeholder.unparsed} for text typed by a player or admin
     * @return one component per line; an unknown key renders as a visible marker, never as an exception
     */
    public List<Component> render(String key, TagResolver... resolvers) {
        List<String> lines = texts.get(key);
        if (lines == null) {
            return List.of(Component.text("[missing message: " + key + "]"));
        }
        return lines.stream().map(line -> MINI.deserialize(line, resolvers)).toList();
    }

    /** Renders a message into one component, the lines separated by line breaks (for use inside another text). */
    public Component joined(String key, TagResolver... resolvers) {
        return Component.join(net.kyori.adventure.text.JoinConfiguration.newlines(), render(key, resolvers));
    }

    /** Renders a message and sends every line. */
    public void send(Audience to, String key, TagResolver... resolvers) {
        render(key, resolvers).forEach(to::sendMessage);
    }

    private static Map<String, List<String>> read(ConfigurationSection section) {
        Map<String, List<String>> result = new LinkedHashMap<>();
        for (String key : section.getKeys(true)) {
            Object value = section.get(key);
            if (value instanceof String text) {
                result.put(key, List.of(text));
            } else if (value instanceof List<?> list) {
                result.put(key, list.stream().map(String::valueOf).toList());
            }
        }
        return result;
    }
}
