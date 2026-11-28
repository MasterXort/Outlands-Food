package ru.outlands.food;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.bukkit.plugin.java.JavaPlugin;
import ru.outlands.food.config.BukkitItemKeyChecker;
import ru.outlands.food.config.ConfigIssue;
import ru.outlands.food.config.ConfigLoadResult;
import ru.outlands.food.config.ConfigLoader;
import ru.outlands.food.config.FoodConfig;
import ru.outlands.food.config.model.Settings;
import ru.outlands.food.core.ItemIdentity;
import ru.outlands.food.integration.NexoIdResolver;
import ru.outlands.food.listener.TaggingListener;
import ru.outlands.food.preservation.ConstantPreservationProvider;
import ru.outlands.food.service.PlayerScanner;
import ru.outlands.food.service.SpoilService;
import ru.outlands.food.service.StageHooks;
import ru.outlands.food.task.PeriodicScanTask;
import ru.outlands.food.task.ScanSchedule;

/**
 * Entry point of Outlands-Food: real-time food spoilage.
 *
 * <p>Stage 4 wiring: configs, the spoilage service, the tagging triggers and the periodic scan. Food components,
 * rot, cooking, Nexo, the API and the command are added in later stages.
 */
public final class OutlandsFoodPlugin extends JavaPlugin {

    private SpoilService service;

    @Override
    public void onEnable() {
        FoodConfig config = loadConfig();
        service = new SpoilService(this, config, new ItemIdentity(NexoIdResolver.NONE),
                new ConstantPreservationProvider(), StageHooks.NONE, getLogger());
        PlayerScanner scanner = new PlayerScanner(service);
        getServer().getPluginManager().registerEvents(new TaggingListener(this, service, scanner), this);
        ScanSchedule schedule = ScanSchedule.of(config.settings().scanInterval());
        getServer().getScheduler().runTaskTimer(this, new PeriodicScanTask(getServer(), scanner, schedule), 1L, 1L);
        if (getServer().getPluginManager().getPlugin("Nexo") != null) {
            getLogger().warning("Nexo is installed, but Nexo items are not recognised yet (Nexo stage): they are"
                    + " treated like their base material. Do not use this build on a server with Nexo food.");
        }
        getLogger().info("Outlands-Food " + getPluginMeta().getVersion() + " enabled: "
                + config.profiles().size() + " profiles, scan every " + schedule.intervalTicks() + " ticks");
    }

    @Override
    public void onDisable() {
        getLogger().info("Outlands-Food disabled");
    }

    /**
     * Copies the default configs on the first start and loads them. Problems are logged; a profile with errors is
     * not loaded and the others work. If loading fails completely the plugin runs with no profiles (no food spoils).
     */
    private FoodConfig loadConfig() {
        Path folder = getDataFolder().toPath();
        if (!Files.exists(folder.resolve("config.yml"))) {
            ConfigLoader.DEFAULT_RESOURCES.forEach(resource -> saveResource(resource, false));
        }
        try {
            ConfigLoadResult result = new ConfigLoader(new BukkitItemKeyChecker()).load(folder);
            for (ConfigIssue issue : result.issues()) {
                if (issue.severity() == ConfigIssue.Severity.ERROR) {
                    getLogger().severe(issue.format());
                } else {
                    getLogger().warning(issue.format());
                }
            }
            if (result.errorCount() > 0) {
                getLogger().severe(result.errorCount() + " config error(s): the entries above were not loaded,"
                        + " everything else works");
            }
            return result.config();
        } catch (RuntimeException e) {
            getLogger().severe("Cannot load the configs, no food will spoil: " + e);
            return new FoodConfig(Settings.defaults(), Map.of(), Map.of(), Map.of(), Map.of());
        }
    }
}
