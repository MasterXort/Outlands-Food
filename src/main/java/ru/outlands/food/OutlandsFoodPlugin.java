package ru.outlands.food;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import org.bukkit.inventory.Inventory;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;
import ru.outlands.food.api.OutlandsFoodApi;
import ru.outlands.food.config.BukkitEffectTypeChecker;
import ru.outlands.food.config.BukkitItemKeyChecker;
import ru.outlands.food.config.ConfigIssue;
import ru.outlands.food.config.ConfigLoadResult;
import ru.outlands.food.config.ConfigLoader;
import ru.outlands.food.config.FoodConfig;
import ru.outlands.food.config.ItemKeyChecker;
import ru.outlands.food.config.model.Settings;
import ru.outlands.food.core.ItemIdentity;
import ru.outlands.food.integration.NexoIdResolver;
import ru.outlands.food.integration.NexoSupport;
import ru.outlands.food.listener.ConsumeListener;
import ru.outlands.food.listener.CookingListener;
import ru.outlands.food.listener.CraftingListener;
import ru.outlands.food.listener.FoodLevelFallbackListener;
import ru.outlands.food.listener.RotInteractionListener;
import ru.outlands.food.listener.TaggingListener;
import ru.outlands.food.preservation.ConstantPreservationProvider;
import org.bukkit.inventory.ItemStack;
import ru.outlands.food.config.model.Profile;
import ru.outlands.food.config.model.Stage;
import ru.outlands.food.service.CookingService;
import ru.outlands.food.service.CraftingService;
import ru.outlands.food.service.FirstOfItemKeyFactory;
import ru.outlands.food.service.FoodComponentApplier;
import ru.outlands.food.service.ItemKeyFactory;
import ru.outlands.food.service.OutlandsFoodApiImpl;
import ru.outlands.food.service.PlayerScanner;
import ru.outlands.food.service.RotService;
import ru.outlands.food.service.SpoilService;
import ru.outlands.food.service.StageHooks;
import ru.outlands.food.service.StripService;
import ru.outlands.food.service.VanillaItemKeyFactory;
import ru.outlands.food.task.PeriodicScanTask;
import ru.outlands.food.task.ScanSchedule;

/**
 * Entry point of Outlands-Food: real-time food spoilage.
 *
 * <p>Wiring up to stage 9: configs, the spoilage service, the tagging triggers, the periodic scan, food components,
 * eating, rot, cooking, crafting, Nexo and the public API ({@link OutlandsFoodApi}, registered with the services
 * manager). The command is added in a later stage.
 */
public final class OutlandsFoodPlugin extends JavaPlugin {

    /**
     * Spec 7.2 fallback: set nutrition and saturation by hand on eating. Off until a server test shows that the
     * game does not apply the components written onto the item (see HANDOFF-food.md).
     */
    private static final boolean FOOD_LEVEL_FALLBACK = false;

    private SpoilService service;
    private ItemKeyChecker keyChecker;

    @Override
    public void onEnable() {
        ItemKeyChecker vanillaChecker = new BukkitItemKeyChecker();
        NexoSupport nexo = connectNexo(vanillaChecker);
        keyChecker = nexo == null ? vanillaChecker : nexo.checker();
        FoodConfig config = loadConfig();
        Function<ItemStack, FoodComponentApplier.Base> prototypes = nexo == null
                ? FoodComponentApplier.vanillaPrototypes() : nexo.prototypes(FoodComponentApplier.vanillaPrototypes());
        FoodComponentApplier applier = new FoodComponentApplier(prototypes, getLogger());
        ItemKeyFactory itemFactory = nexo == null ? new VanillaItemKeyFactory()
                : new FirstOfItemKeyFactory(List.of(new VanillaItemKeyFactory(), nexo.itemFactory()));
        ItemIdentity identity = new ItemIdentity(nexo == null ? NexoIdResolver.NONE : nexo.idResolver());
        RotService rot = new RotService(itemFactory, getLogger());
        StageHooks hooks = new StageHooks() {
            @Override
            public void onStageDisplayed(ItemStack item, Profile profile, Stage stage) {
                applier.apply(item, stage);
            }

            @Override
            public Optional<ItemStack> onRotten(ItemStack food, Profile profile, Inventory place) {
                return rot.convert(food, profile, place);
            }
        };
        service = new SpoilService(this, config, identity,
                new ConstantPreservationProvider(), hooks, getLogger());
        getServer().getServicesManager().register(OutlandsFoodApi.class,
                new OutlandsFoodApiImpl(service, new StripService(service, applier)), this, ServicePriority.Normal);
        PlayerScanner scanner = new PlayerScanner(service);
        getServer().getPluginManager().registerEvents(new TaggingListener(this, service, scanner), this);
        getServer().getPluginManager().registerEvents(new ConsumeListener(service), this);
        getServer().getPluginManager().registerEvents(new RotInteractionListener(service, identity, itemFactory), this);
        getServer().getPluginManager().registerEvents(new CookingListener(new CookingService(service, rot)), this);
        getServer().getPluginManager().registerEvents(new CraftingListener(new CraftingService(service)), this);
        if (FOOD_LEVEL_FALLBACK) {
            getServer().getPluginManager().registerEvents(new FoodLevelFallbackListener(this, service, applier), this);
        }
        ScanSchedule schedule = ScanSchedule.of(config.settings().scanInterval());
        getServer().getScheduler().runTaskTimer(this, new PeriodicScanTask(getServer(), scanner, schedule), 1L, 1L);
        if (nexo != null) {
            nexo.listen(this, this::reloadAfterNexo);
        }
        getLogger().info("Outlands-Food " + getPluginMeta().getVersion() + " enabled: "
                + config.profiles().size() + " profiles, scan every " + schedule.intervalTicks() + " ticks");
    }

    @Override
    public void onDisable() {
        getServer().getServicesManager().unregisterAll(this);
        getLogger().info("Outlands-Food disabled");
    }

    /**
     * Connects to Nexo if it is enabled. The Nexo classes are only touched from {@link NexoSupport}, which is only
     * created here, so the plugin loads and works on a server without Nexo.
     *
     * @return the Nexo bridge, or {@code null} without Nexo (or when its API does not match)
     */
    private NexoSupport connectNexo(ItemKeyChecker vanilla) {
        if (!getServer().getPluginManager().isPluginEnabled("Nexo")) {
            return null;
        }
        try {
            NexoSupport nexo = new NexoSupport(vanilla);
            getLogger().info("Nexo found: nexo: items are recognised");
            return nexo;
        } catch (LinkageError e) {
            getLogger().severe("Nexo is enabled, but its API does not match what this plugin was built against ("
                    + e + "). Nexo items are NOT recognised: they are treated like their base material.");
            return null;
        }
    }

    /**
     * Runs on {@code NexoItemsLoadedEvent} (also after {@code /nexo reload}): the Nexo keys of the configs can be
     * checked now, so the configs are loaded again and handed to the service. Always on the main thread.
     */
    private void reloadAfterNexo() {
        if (!getServer().isPrimaryThread()) {
            getServer().getScheduler().runTask(this, this::reloadAfterNexo);
            return;
        }
        service.reconfigure(loadConfig());
        getLogger().info("Nexo items loaded: configs checked again, " + service.config().profiles().size()
                + " profiles");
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
            ConfigLoadResult result = new ConfigLoader(keyChecker, new BukkitEffectTypeChecker()).load(folder);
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
