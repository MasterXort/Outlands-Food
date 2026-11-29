package ru.outlands.food.command;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStreamReader;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class MessagesTest {

    private static final PlainTextComponentSerializer PLAIN = PlainTextComponentSerializer.plainText();

    private static YamlConfiguration yaml(String text) {
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.loadFromString(text);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
        return yaml;
    }

    private static List<String> plain(List<Component> lines) {
        return lines.stream().map(PLAIN::serialize).toList();
    }

    static YamlConfiguration shippedDefaults() {
        try (var in = MessagesTest.class.getResourceAsStream("/messages.yml")) {
            assertNotNull(in, "messages.yml is missing from the jar resources");
            return YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }

    static Messages shipped() {
        return Messages.load(shippedDefaults(), shippedDefaults());
    }

    @Test
    void aTextIsRenderedAsMiniMessageWithItsPlaceholders() {
        Messages messages = Messages.load(yaml("greet: \"<green>Hi <name>\""), yaml(""));
        List<Component> lines = messages.render("greet", Placeholder.unparsed("name", "Bob"));
        assertEquals(List.of("Hi Bob"), plain(lines));
    }

    @Test
    void aListIsRenderedAsSeveralLines() {
        Messages messages = Messages.load(yaml("lines:\n  - one\n  - two"), yaml(""));
        assertEquals(List.of("one", "two"), plain(messages.render("lines")));
    }

    @Test
    void nestedKeysAreAddressedWithADot() {
        Messages messages = Messages.load(yaml("errors:\n  not_food: nope"), yaml(""));
        assertEquals(List.of("nope"), plain(messages.render("errors.not_food")));
    }

    @Test
    void aKeyMissingFromTheFileFallsBackToTheShippedText() {
        Messages messages = Messages.load(yaml("a: mine"), yaml("a: theirs\nb: default b"));
        assertEquals(List.of("mine"), plain(messages.render("a")));
        assertEquals(List.of("default b"), plain(messages.render("b")));
        assertEquals(List.of("b"), messages.missingKeys());
    }

    @Test
    void anUnknownKeyIsShownAsItself() {
        Messages messages = Messages.load(yaml(""), yaml(""));
        assertEquals(List.of("[missing message: nope]"), plain(messages.render("nope")));
    }

    @Test
    void joinedPutsTheLinesOfAKeyIntoOneComponent() {
        Messages messages = Messages.load(yaml("lines:\n  - one\n  - two"), yaml(""));
        assertEquals("one\ntwo", PLAIN.serialize(messages.joined("lines")));
    }

    @Test
    void unparsedPlaceholdersCannotInjectMiniMessage() {
        Messages messages = Messages.load(yaml("t: \"Got <input>\""), yaml(""));
        List<Component> lines = messages.render("t", Placeholder.unparsed("input", "<red>boom"));
        assertEquals(List.of("Got <red>boom"), plain(lines));
    }

    @Test
    void everyKeyTheCodeUsesExistsInTheShippedMessagesFile() throws Exception {
        YamlConfiguration shipped = shippedDefaults();
        int checked = 0;
        for (Field field : MessageKeys.class.getDeclaredFields()) {
            if (Modifier.isStatic(field.getModifiers()) && field.getType() == String.class) {
                String key = (String) field.get(null);
                assertTrue(shipped.contains(key), "messages.yml has no key " + key);
                checked++;
            }
        }
        assertTrue(checked >= 10, "reflection found too few message keys: " + checked);
    }

    @Test
    void theShippedFileLoadsWithoutFallbacks() {
        assertEquals(List.of(), shipped().missingKeys());
    }
}
