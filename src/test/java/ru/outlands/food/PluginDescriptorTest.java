package ru.outlands.food;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Checks that plugin.yml is well formed and points at a real plugin class. No server needed. */
class PluginDescriptorTest {

    private static YamlConfiguration descriptor;

    @BeforeAll
    static void loadDescriptor() throws Exception {
        try (InputStream in = PluginDescriptorTest.class.getResourceAsStream("/plugin.yml")) {
            assertNotNull(in, "plugin.yml is missing from resources");
            descriptor = YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
    }

    @Test
    void mainClassExistsAndIsAPlugin() throws Exception {
        Class<?> main = Class.forName(descriptor.getString("main"), false, getClass().getClassLoader());
        assertTrue(JavaPlugin.class.isAssignableFrom(main));
    }

    @Test
    void nameAndVersionAreSet() {
        assertEquals("Outlands-Food", descriptor.getString("name"));
        String version = descriptor.getString("version");
        assertNotNull(version);
        assertFalse(version.contains("$"), "version placeholder was not expanded: " + version);
    }

    @Test
    void softDependsOnNexoAndShopkeepers() {
        assertEquals(java.util.List.of("Nexo", "Shopkeepers"), descriptor.getStringList("softdepend"));
    }

    @Test
    void declaresOpOnlyPermissionForEveryCommand() {
        for (String command : java.util.List.of("reload", "info", "set", "strip")) {
            String path = "permissions.outlands-food." + command + ".default";
            assertEquals("op", descriptor.getString(path), path);
        }
    }

    @Test
    void doesNotDeclareCommandOrAliasesInYaml() {
        // The command is registered via Brigadier and must have no aliases.
        assertFalse(descriptor.contains("commands"));
    }
}
