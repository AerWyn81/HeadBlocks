package fr.aerwyn81.headblocks;

import de.tr7zw.changeme.nbtapi.NBT;
import de.tr7zw.changeme.nbtapi.utils.MinecraftVersion;
import fr.aerwyn81.headblocks.commands.HBCommandExecutor;
import fr.aerwyn81.headblocks.data.HeadLocation;
import fr.aerwyn81.headblocks.data.hunt.HBHunt;
import fr.aerwyn81.headblocks.data.hunt.behavior.SpawnBehavior;
import fr.aerwyn81.headblocks.data.hunt.behavior.spawn.SpawnCompletion;
import fr.aerwyn81.headblocks.data.hunt.behavior.spawn.SpawnOptions;
import fr.aerwyn81.headblocks.data.hunt.setting.HuntConfigKeys;
import fr.aerwyn81.headblocks.events.*;
import fr.aerwyn81.headblocks.holograms.EnumTypeHologram;
import fr.aerwyn81.headblocks.hooks.*;
import fr.aerwyn81.headblocks.hooks.visual.VisualProviderHook;
import fr.aerwyn81.headblocks.hooks.visual.VisualProviders;
import fr.aerwyn81.headblocks.platform.Platform;
import fr.aerwyn81.headblocks.platform.Platforms;
import fr.aerwyn81.headblocks.runnables.AreaOutlineTask;
import fr.aerwyn81.headblocks.runnables.GlobalTask;
import fr.aerwyn81.headblocks.runnables.TimedRunTask;
import fr.aerwyn81.headblocks.services.ConfigService;
import fr.aerwyn81.headblocks.utils.bukkit.*;
import fr.aerwyn81.headblocks.utils.config.ConfigUpdater;
import fr.aerwyn81.headblocks.utils.config.LegacySpinMigration;
import fr.aerwyn81.headblocks.utils.internal.LogUtil;
import fr.aerwyn81.headblocks.utils.scheduler.SchedulerAdapter;
import fr.aerwyn81.headblocks.utils.scheduler.Task;
import org.bstats.bukkit.Metrics;
import org.bstats.charts.AdvancedBarChart;
import org.bstats.charts.SimplePie;
import org.bstats.charts.SingleLineChart;
import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;
import org.holoeasy.HoloEasy;

import java.io.File;
import java.io.IOException;
import java.util.*;

@SuppressWarnings("ConstantConditions")
public final class HeadBlocks extends JavaPlugin {
    private static final String CONFIG_YML = "config.yml";

    private static HeadBlocks instance;
    public static boolean isPlaceholderApiActive;
    public static boolean isReloadInProgress;
    public static boolean isHeadDatabaseActive;
    public static boolean isHeadDBActive;
    public static boolean isPacketEventsActive;

    private ServiceRegistry serviceRegistry;
    private ConfigService earlyConfigService;
    private Platform platform;
    private SchedulerAdapter scheduler;
    private Task globalTask;
    private Task timedRunTask;
    private Task areaOutlineTask;
    private Task visualTask;
    private HeadDatabaseHook headDatabaseHook;
    private AbstractHeadDBHook headDBHook;
    private PacketEventsHook packetEventsHook;

    private HoloEasy holoEasyLib;

    @Override
    public void onLoad() {
        LogUtil.initialize(getLogger());

        packetEventsHook = new PacketEventsHook();
        var isPacketEventsLoaded = packetEventsHook.load(this);

        File configFile = new File(getDataFolder(), CONFIG_YML);
        LegacySpinMigration.migrate(configFile, new File(getDataFolder(), "hunts"));
        saveDefaultConfig();
        try {
            ConfigUpdater.update(this, CONFIG_YML, configFile, Arrays.asList("tieredRewards", "heads", "headsTheme"));
        } catch (IOException e) {
            LogUtil.error("Error while loading config file: {0}", e.getMessage());
            getPluginLoader().disablePlugin(this);
            return;
        }
        reloadConfig();

        earlyConfigService = new ConfigService(configFile);

        if (EnumTypeHologram.getEnumFromText(earlyConfigService.hologramPlugin()) != EnumTypeHologram.DEFAULT) {
            if (isPacketEventsLoaded) {
                holoEasyLib = new HoloEasy(this);
            } else if (earlyConfigService.hologramsEnabled()) {
                LogUtil.error("Error while loading Holograms: PacketEvents is not loaded.");
            }
        }
    }

    private static void setInstance(HeadBlocks plugin) {
        instance = plugin;
    }

    private static void detectPluginIntegrations() {
        isHeadDatabaseActive = Bukkit.getPluginManager().isPluginEnabled("HeadDatabase");
        isHeadDBActive = Bukkit.getPluginManager().isPluginEnabled("HeadDB");
        isPlaceholderApiActive = Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI");
        isPacketEventsActive = Bukkit.getPluginManager().isPluginEnabled("packetevents");
    }

    private static void disableHeadDatabase() {
        isHeadDatabaseActive = false;
    }

    private static void disableHeadDB() {
        isHeadDBActive = false;
    }

    public static void setReloadInProgress(boolean reloadInProgress) {
        isReloadInProgress = reloadInProgress;
    }

    @Override
    public void onEnable() {
        setInstance(this);

        initializeExternals();

        LogUtil.info("HeadBlocks initializing...");

        File configFile = new File(getDataFolder(), CONFIG_YML);
        File locationFile = new File(getDataFolder(), "locations.yml");

        if (!VersionUtils.isAtLeastVersion(VersionUtils.V1_20_R1)) {
            LogUtil.error("***** --------------------------------------- *****");
            LogUtil.error("HeadBlocks does not support your Minecraft Server version: {0}", VersionUtils.getVersion());
            LogUtil.error("***** --------------------------------------- *****");
            getPluginLoader().disablePlugin(this);
            return;
        }

        detectPluginIntegrations();

        // --- Create ServiceRegistry (DI wiring) ---
        this.platform = Platforms.load();
        LogUtil.info("Platform: {0}", platform.name());

        PluginProvider pluginProvider = new HeadBlocksPluginProvider(this);
        CommandDispatcher commandDispatcher = new BukkitCommandDispatcher();
        this.scheduler = platform.createScheduler(this);

        Map<String, HeadProviderHook> providers = createHeadProviders(pluginProvider);

        var visualProviders = VisualProviders.detect(Bukkit.getPluginManager()::isPluginEnabled);

        this.serviceRegistry = new ServiceRegistry(
                pluginProvider, scheduler, commandDispatcher, platform,
                configFile, locationFile, holoEasyLib, earlyConfigService, providers, visualProviders);

        for (var visualProvider : visualProviders.values()) {
            visualProvider.register(this, () -> scheduler.runTask(() -> {
                serviceRegistry.getHeadService().reloadCatalog();
                serviceRegistry.getVisualService().retryNow();
            }));
        }

        packetEventsHook.init(serviceRegistry);

        if (isPlaceholderApiActive) {
            new PlaceholderHook(serviceRegistry).register();
        }

        startInternalTaskTimer();

        if (isHeadDatabaseActive && !this.headDatabaseHook.init(serviceRegistry)) {
            disableHeadDatabase();
        }
        if (isHeadDBActive && !this.headDBHook.init(serviceRegistry)) {
            disableHeadDB();
        }

        if (!platform.registerCommand(this, "headblocks", List.of("hb"),
                "Plugin command", new HBCommandExecutor(serviceRegistry))) {
            LogUtil.error("Cannot register the /headblocks command, disabling the plugin.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        registerListeners(visualProviders);

        timedRunTask = scheduler.runTaskTimer(new TimedRunTask(serviceRegistry), 0, 2);
        areaOutlineTask = scheduler.runTaskTimer(new AreaOutlineTask(serviceRegistry), 20, 10);
        serviceRegistry.getSpawnService().start();
        serviceRegistry.getVisualService().spawnLoaded();
        serviceRegistry.getVisibilityService().loadOnlinePlayers();
        visualTask = scheduler.runTaskTimer(() -> serviceRegistry.getVisualService().tick(), 20, 20);

        if (serviceRegistry.getConfigService().metricsEnabled()) {
            startMetrics();
        }

        LogUtil.success("HeadBlocks successfully loaded!");
    }

    private Map<String, HeadProviderHook> createHeadProviders(PluginProvider pluginProvider) {
        Map<String, HeadProviderHook> providers = new LinkedHashMap<>();
        if (isHeadDatabaseActive) {
            this.headDatabaseHook = new HeadDatabaseHook(pluginProvider);
            providers.put(headDatabaseHook.prefix(), headDatabaseHook);
        }
        if (isHeadDBActive) {
            this.headDBHook = createHeadDBHook(pluginProvider);
            providers.put(headDBHook.prefix(), headDBHook);
        }
        return providers;
    }

    private AbstractHeadDBHook createHeadDBHook(PluginProvider pluginProvider) {
        try {
            Class.forName(HeadDB7Hook.SERVICE_CLASS);
            return new HeadDB7Hook(pluginProvider, scheduler);
        } catch (ClassNotFoundException e) {
            return new HeadDBHook(pluginProvider, scheduler);
        }
    }

    private void registerListeners(Map<String, VisualProviderHook> visualProviders) {
        Bukkit.getPluginManager().registerEvents(new OnPlayerInteractEvent(serviceRegistry), this);
        Bukkit.getPluginManager().registerEvents(new OnPlayerBreakBlockEvent(serviceRegistry), this);
        Bukkit.getPluginManager().registerEvents(new OnPlayerPlaceBlockEvent(serviceRegistry), this);
        Bukkit.getPluginManager().registerEvents(new OthersEvent(serviceRegistry), this);
        Bukkit.getPluginManager().registerEvents(new OnPlayerClickInventoryEvent(serviceRegistry), this);
        Bukkit.getPluginManager().registerEvents(new OnPlayerChatEvent(serviceRegistry), this);
        Bukkit.getPluginManager().registerEvents(new OnPressurePlateEvent(serviceRegistry), this);
        Bukkit.getPluginManager().registerEvents(new OnPlayerMoveEvent(serviceRegistry), this);
        var headEntityEvent = new OnHeadEntityEvent(serviceRegistry);
        Bukkit.getPluginManager().registerEvents(headEntityEvent, this);
        for (var visualProvider : visualProviders.values()) {
            visualProvider.listenInteractions(this, headEntityEvent);
        }
    }

    private void startMetrics() {
        var m = new Metrics(this, 15495);
        m.addCustomChart(new SimplePie("database_type", () -> serviceRegistry.getStorageService().selectedStorageType()));
        m.addCustomChart(new SingleLineChart("heads", () -> serviceRegistry.getHeadService().getChargedHeadLocations().size()));
        m.addCustomChart(new SimplePie("lang", () -> serviceRegistry.getLanguageService().language()));
        m.addCustomChart(new SingleLineChart("hunts", () -> (int) serviceRegistry.getHuntService().getAllHunts().stream().filter(hunt -> !hunt.isDefault()).count()));
        m.addCustomChart(new AdvancedBarChart("huntBehaviors", this::huntBehaviorsChart));
        m.addCustomChart(new AdvancedBarChart("visualTypes", this::visualTypesChart));
        m.addCustomChart(new AdvancedBarChart("features", this::featuresChart));
        m.addCustomChart(new AdvancedBarChart("spawnFeatures", () -> spawnFeatures(serviceRegistry.getHuntService().getAllHunts())));
    }

    private Map<String, int[]> huntBehaviorsChart() {
        Map<String, int[]> map = new HashMap<>();
        for (var hunt : serviceRegistry.getHuntService().getAllHunts()) {
            for (var behavior : hunt.getBehaviors()) {
                String name = behavior.getClass().getSimpleName().replace("Behavior", "");
                map.merge(name, new int[]{1}, (a, b) -> new int[]{a[0] + b[0]});
            }
        }
        return map;
    }

    private Map<String, int[]> visualTypesChart() {
        Map<String, int[]> map = new HashMap<>();
        for (var type : serviceRegistry.getVisualService().visualTypesInUse()) {
            map.put(type, new int[]{1});
        }
        return map;
    }

    private Map<String, int[]> featuresChart() {
        var heads = serviceRegistry.getHeadService().getChargedHeadLocations();
        Map<String, int[]> map = new HashMap<>();
        var enabled = new int[]{1, 0};
        var disabled = new int[]{0, 1};

        map.put("Order", heads.stream().anyMatch(h -> h.getOrderIndex() != -1) ? enabled : disabled);
        map.put("Hint sound", heads.stream().anyMatch(HeadLocation::isHintSoundEnabled) ? enabled : disabled);
        map.put("Hint action bar", heads.stream().anyMatch(HeadLocation::isHintActionBarEnabled) ? enabled : disabled);
        map.put("Hint rewards", heads.stream().anyMatch(h -> !h.getRewards().isEmpty()) ? enabled : disabled);
        map.put("Hide heads", serviceRegistry.getHuntService().getAllHunts().stream()
                .anyMatch(hunt -> hunt.getConfig().get(HuntConfigKeys.HIDE_FOUND_HEADS)) ? enabled : disabled);
        map.put("Spin mode", serviceRegistry.getHuntService().getAllHunts().stream()
                .anyMatch(hunt -> hunt.getConfig().isSpinEnabled()) ? enabled : disabled);

        return map;
    }

    static Map<String, int[]> spawnFeatures(Collection<HBHunt> hunts) {
        var spawns = hunts.stream()
                .flatMap(hunt -> hunt.getBehaviors().stream())
                .filter(SpawnBehavior.class::isInstance)
                .map(SpawnBehavior.class::cast)
                .toList();
        var templates = spawns.stream().flatMap(spawn -> spawn.templates().stream()).toList();

        Map<String, int[]> map = new HashMap<>();
        map.put("Placement points", usage(spawns.stream().anyMatch(s -> s.placement() == SpawnBehavior.Placement.POINTS)));
        map.put("Placement area", usage(spawns.stream().anyMatch(s -> s.placement() == SpawnBehavior.Placement.AREA)));
        map.put("First wins", usage(spawns.stream().anyMatch(s -> s.completion() == SpawnCompletion.FIRST_WINS)));
        map.put("Score in points", usage(spawns.stream().anyMatch(s -> s.options().scoring() == SpawnOptions.Scoring.POINTS)));
        map.put("Interval redraw", usage(spawns.stream().anyMatch(s -> s.respawn().interval())));
        map.put("Reset on activation", usage(spawns.stream().anyMatch(s -> s.options().resetOnActivate())));
        map.put("Announce", usage(spawns.stream().anyMatch(s -> s.options().announce())));
        map.put("Log file", usage(spawns.stream().anyMatch(s -> s.options().log())));
        map.put("Traps", usage(templates.stream().anyMatch(t -> t.trapChance() > 0)));
        map.put("Random reward", usage(templates.stream().anyMatch(t -> t.randomReward() || t.rewardChance() < 100)));
        map.put("Template particles", usage(templates.stream().anyMatch(t -> t.particle() != null)));
        return map;
    }

    private static int[] usage(boolean used) {
        return used ? new int[]{1, 0} : new int[]{0, 1};
    }

    private void initializeExternals() {
        NBT.preloadApi();

        MinecraftVersion.disableBStats();
    }

    @Override
    public void onDisable() {
        if (platform != null) {
            platform.unregisterCommands();
        }

        cancelTask(globalTask);
        cancelTask(timedRunTask);
        cancelTask(areaOutlineTask);
        cancelTask(visualTask);
        globalTask = timedRunTask = areaOutlineTask = visualTask = null;

        if (scheduler != null) {
            scheduler.cancelAllTasks();
        }

        if (serviceRegistry != null) {
            serviceRegistry.shutdown();
        }

        packetEventsHook.unload();

        if (holoEasyLib != null) {
            //noinspection UnstableApiUsage
            holoEasyLib.destroyPools();
        }

        LogUtil.info("HeadBlocks disabled!");
    }

    private void cancelTask(Task task) {
        if (task != null) {
            task.cancel();
        }
    }

    public void startInternalTaskTimer() {
        if (this.globalTask != null) {
            this.globalTask.cancel();
            this.globalTask = null;
        }

        this.globalTask = scheduler.runTaskTimer(new GlobalTask(serviceRegistry), 0,
                serviceRegistry.getConfigService().delayGlobalTask());
    }

    public static HeadBlocks getInstance() {
        return instance;
    }

    public static SchedulerAdapter getScheduler() {
        return instance.scheduler;
    }

    public ServiceRegistry getServiceRegistry() {
        return serviceRegistry;
    }

    public HeadDatabaseHook getHeadDatabaseHook() {
        return headDatabaseHook;
    }

    public void setHeadDatabaseHook(HeadDatabaseHook headDatabaseHook) {
        this.headDatabaseHook = headDatabaseHook;
    }

    public AbstractHeadDBHook getHeadDBHook() {
        return headDBHook;
    }

    public void setHeadDBHook(AbstractHeadDBHook headDBHook) {
        this.headDBHook = headDBHook;
    }

    public HoloEasy getHoloEasyLib() {
        return holoEasyLib;
    }

    public PacketEventsHook getPacketEventsHook() {
        return packetEventsHook;
    }
}
