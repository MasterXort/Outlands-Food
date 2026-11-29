package ru.outlands.food.command;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class SubcommandTest {

    @Test
    void literalsAreInTheOrderOfTheSpec() {
        assertEquals(List.of("reload", "info", "set", "strip"),
                java.util.Arrays.stream(Subcommand.values()).map(Subcommand::literal).toList());
    }

    @Test
    void permissionIsThePluginNamespacePlusTheLiteral() {
        assertEquals("outlands-food.reload", Subcommand.RELOAD.permission());
        assertEquals("outlands-food.strip", Subcommand.STRIP.permission());
    }

    @Test
    void anOpSeesEverySubcommand() {
        assertEquals(List.of(Subcommand.RELOAD, Subcommand.INFO, Subcommand.SET, Subcommand.STRIP),
                Subcommand.visibleTo(permission -> true));
    }

    @Test
    void onlySubcommandsWithAPermissionAreVisible() {
        Set<String> held = Set.of("outlands-food.info", "outlands-food.set");
        assertEquals(List.of(Subcommand.INFO, Subcommand.SET), Subcommand.visibleTo(held::contains));
    }

    @Test
    void withoutAnyPermissionNothingIsVisible() {
        assertTrue(Subcommand.visibleTo(permission -> false).isEmpty());
    }

    @Test
    void everyPermissionIsDeclaredInPluginYmlAsOpOnly() throws Exception {
        YamlConfiguration descriptor;
        try (var in = getClass().getResourceAsStream("/plugin.yml")) {
            descriptor = YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
        for (Subcommand subcommand : Subcommand.values()) {
            String path = "permissions." + subcommand.permission() + ".default";
            assertEquals("op", descriptor.getString(path), path);
        }
    }
}
