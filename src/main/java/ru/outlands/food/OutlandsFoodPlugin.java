package ru.outlands.food;

import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.Inventory;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import ru.outlands.food.api.OutlandsFoodApi;
import ru.outlands.food.command.FoodCommand;
import ru.outlands.food.command.Messages;
import ru.outlands.food.command.ReloadReport;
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
import ru.outlands.food.integration.FoodStockPolicy;
import ru.outlands.food.integration.NexoSupport;
import ru.outlands.food.integration.ShopkeepersSupport;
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
 * <p>Wiring: configs and {@code messages.yml}, the spoilage service, the tagging triggers, the periodic scan, food
 * components, eating, rot, cooking, crafting, Nexo, the public API ({@link OutlandsFoodApi}, registered with the
 * services manager) and the {@code /outlands-food} command (Brigadier, registered through the lifecycle API).
 */
public final class OutlandsFoodPlugin extends JavaPlugin {

    /**
     * Spec 7.2 fallback: set nutrition and saturation by hand on eating. Off until a server test shows that the
     * game does not apply the components written onto the item (see HANDOFF-food.md).
     */
    private static final boolean FOOD_LEVEL_FALLBACK = false;

    private static final String MESSAGES_FILE = "messages.yml";

    private SpoilService service;
    private ItemKeyChecker keyChecker;
    private PlayerScanner scanner;
    private BukkitTask scanTask;
    /** Replaced as a whole by {@code reload}; the command reads it through a supplier. */
    private volatile Messages messages;
    /** Takes the stock policy back from Shopkeepers; {@code null} without Shopkeepers. */
    private Runnable shopkeepersStop;

    @Override
    public void onEnable() {
        ItemKeyChecker vanillaChecker = new BukkitItemKeyChecker();
        NexoSupport nexo = connectNexo(vanillaChecker);
        keyChecker = nexo == null ? vanillaChecker : nexo.checker();
        FoodConfig config = loadConfig().config();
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
        StripService stripper = new StripService(service, applier);
        OutlandsFoodApi api = new OutlandsFoodApiImpl(service);
        getServer().getServicesManager().register(OutlandsFoodApi.class, api, this, ServicePriority.Normal);
        messages = loadMessages();
        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> event.registrar().register(
                FoodCommand.create(service, api, () -> messages, this::reloadAll),
                "Outlands-Food: reload, info, set"));
        scanner = new PlayerScanner(service);
        getServer().getPluginManager().registerEvents(new TaggingListener(this, service, scanner), this);
        getServer().getPluginManager().registerEvents(new ConsumeListener(service), this);
        getServer().getPluginManager().registerEvents(new RotInteractionListener(service, identity, itemFactory), this);
        getServer().getPluginManager().registerEvents(new CookingListener(new CookingService(service, rot)), this);
        getServer().getPluginManager().registerEvents(new CraftingListener(new CraftingService(service)), this);
        if (FOOD_LEVEL_FALLBACK) {
            getServer().getPluginManager().registerEvents(new FoodLevelFallbackListener(this, service, applier), this);
        }
        ScanSchedule schedule = startScan(config);
        if (nexo != null) {
            nexo.listen(this, this::reloadAfterNexo);
        }
        connectShopkeepers(stripper, api);
        getLogger().info("Outlands-Food " + getPluginMeta().getVersion() + " enabled: "
                + config.profiles().size() + " profiles, scan every " + schedule.intervalTicks() + " ticks");
    }

    @Override
    public void onDisable() {
        if (shopkeepersStop != null) {
            try {
                shopkeepersStop.run();
            } catch (RuntimeException | LinkageError e) {
                getLogger().warning("Cannot take the stock policy back from Shopkeepers: " + e);
            }
            shopkeepersStop = null;
        }
        getServer().getServicesManager().unregisterAll(this);
        getLogger().info("Outlands-Food disabled");
    }

    /**
     * Keeps Shopkeepers' trade templates clean if Shopkeepers is enabled. The Shopkeepers classes are only touched from
     * {@link ShopkeepersSupport}, so the plugin loads and works on a server without Shopkeepers.
     */
    private void connectShopkeepers(StripService stripper, OutlandsFoodApi api) {
        if (!getServer().getPluginManager().isPluginEnabled("Shopkeepers")) {
            return;
        }
        try {
            Supplier<Set<String>> refused = () -> service.config().settings().refuseStages();
            ShopkeepersSupport support = new ShopkeepersSupport(this, stripper,
                    new FoodStockPolicy(stripper, service, api, refused), refused, () -> messages);
            support.start();
            shopkeepersStop = support::stop;
            getLogger().info("Shopkeepers found: trade templates are kept free of freshness marks, "
                    + "player shops sell food from chests oldest first");
        } catch (LinkageError e) {
            getLogger().severe("Shopkeepers is enabled, but its API does not match what this plugin was built against ("
                    + e + "). Trade templates are NOT cleaned: Shopkeepers shops may refuse food of another batch.");
        }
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
        applyConfig(loadConfig().config());
        getLogger().info("Nexo items loaded: configs checked again, " + service.config().profiles().size()
                + " profiles");
    }

    /**
     * {@code /outlands-food reload} (spec 14): reads every config and {@code messages.yml} again. Always on the main
     * thread (a command).
     *
     * <p>Stacks that already show their stage keep the food components of the OLD multipliers until their stage
     * changes: no rewrite pass is made (owner decision, stage 10).
     *
     * @return what was loaded, for the message to the admin
     */
    private ReloadReport reloadAll() {
        ConfigLoadResult result = loadConfig();
        applyConfig(result.config());
        messages = loadMessages();
        return ReloadReport.of(result);
    }

    /** Hands a loaded config to the service and restarts the scan, whose interval is fixed when the task starts. */
    private void applyConfig(FoodConfig config) {
        service.reconfigure(config);
        startScan(config);
    }

    /** (Re)starts the periodic scan with the interval of the config. */
    private ScanSchedule startScan(FoodConfig config) {
        if (scanTask != null) {
            scanTask.cancel();
        }
        ScanSchedule schedule = ScanSchedule.of(config.settings().scanInterval());
        scanTask = getServer().getScheduler().runTaskTimer(this,
                new PeriodicScanTask(getServer(), scanner, schedule), 1L, 1L);
        return schedule;
    }

    /**
     * Reads {@code messages.yml} (copied from the jar if it is missing, also on a server that already had a
     * {@code config.yml}). Never fails: texts the file lacks fall back to the ones shipped in the jar.
     */
    private Messages loadMessages() {
        File file = new File(getDataFolder(), MESSAGES_FILE);
        if (!file.exists()) {
            saveResource(MESSAGES_FILE, false);
        }
        YamlConfiguration own = YamlConfiguration.loadConfiguration(file);
        YamlConfiguration shipped = new YamlConfiguration();
        try (InputStream in = getResource(MESSAGES_FILE)) {
            if (in != null) {
                shipped = YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
            }
        } catch (IOException e) {
            getLogger().severe("Cannot read the messages shipped in the jar: " + e);
        }
        Messages loaded = Messages.load(own, shipped);
        if (!loaded.missingKeys().isEmpty()) {
            getLogger().warning(MESSAGES_FILE + " lacks " + loaded.missingKeys() + ": the shipped text is used");
        }
        return loaded;
    }

    /**
     * Copies the default configs on the first start and loads them. Problems are logged; a profile with errors is
     * not loaded and the others work. If loading fails completely the plugin runs with no profiles (no food spoils).
     */
    private ConfigLoadResult loadConfig() {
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
            return result;
        } catch (RuntimeException e) {
            getLogger().severe("Cannot load the configs, no food will spoil: " + e);
            return new ConfigLoadResult(new FoodConfig(Settings.defaults(), Map.of(), Map.of(), Map.of(), Map.of()),
                    List.of(new ConfigIssue(ConfigIssue.Severity.ERROR, "config", null, e.toString())));
        }
    }
}
