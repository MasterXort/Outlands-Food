package ru.outlands.food;

import org.bukkit.plugin.java.JavaPlugin;

/**
 * Entry point of Outlands-Food: real-time food spoilage.
 *
 * <p>Stage 1 skeleton: nothing is wired yet. Config loading, listeners and the command are added in later stages.
 */
public final class OutlandsFoodPlugin extends JavaPlugin {

    @Override
    public void onEnable() {
        getLogger().info("Outlands-Food " + getPluginMeta().getVersion() + " enabled");
    }

    @Override
    public void onDisable() {
        getLogger().info("Outlands-Food disabled");
    }
}
