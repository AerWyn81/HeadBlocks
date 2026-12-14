package fr.aerwyn81.headblocks.services;

import fr.aerwyn81.headblocks.ServiceRegistry;
import fr.aerwyn81.headblocks.data.HeadLocation;
import fr.aerwyn81.headblocks.data.hunt.HBHunt;
import fr.aerwyn81.headblocks.data.hunt.HuntConfig;
import fr.aerwyn81.headblocks.data.hunt.HuntPreset;
import fr.aerwyn81.headblocks.data.hunt.HuntState;
import fr.aerwyn81.headblocks.data.hunt.behavior.Behavior;
import fr.aerwyn81.headblocks.data.hunt.behavior.OrderedBehavior;
import fr.aerwyn81.headblocks.data.hunt.behavior.SpawnBehavior;
import fr.aerwyn81.headblocks.data.hunt.requirement.RequirementMode;
import fr.aerwyn81.headblocks.data.hunt.requirement.RequirementSet;
import fr.aerwyn81.headblocks.data.hunt.requirement.RequirementType;
import fr.aerwyn81.headblocks.data.hunt.requirement.types.AreaRequirement;
import fr.aerwyn81.headblocks.data.hunt.setting.HuntConfigKeys;
import fr.aerwyn81.headblocks.data.hunt.setting.HuntSetting;
import fr.aerwyn81.headblocks.utils.bukkit.PluginProvider;
import fr.aerwyn81.headblocks.utils.config.Migrations;
import fr.aerwyn81.headblocks.utils.config.YamlFiles;
import fr.aerwyn81.headblocks.utils.internal.LogUtil;
import fr.aerwyn81.headblocks.utils.scheduler.SchedulerAdapter;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.Consumer;

public class HuntConfigService {
    private static final String BEHAVIORS = "behaviors";
    private static final String REQUIREMENTS = "requirements";
    private static final String DEFAULT = "default";
    private static final String DISPLAY_NAME = "displayName";
    private static final String STATE = "state";
    private static final String PRIORITY = "priority";
    private static final String CONFIG_SECTION = "config";
    private static final String CONFIG = "config.";
    private static final String DEFAULT_INHERITS_CONFIG = "default-hunt-inherits-config";
    private static final List<HuntSetting<?>> COPIED_FROM_CONFIG_YML = List.of(
            HuntConfigKeys.HEAD_CLICK_MESSAGES, HuntConfigKeys.HEAD_CLICK_TITLE_ENABLED,
            HuntConfigKeys.HEAD_CLICK_TITLE_FIRST_LINE, HuntConfigKeys.HEAD_CLICK_TITLE_SUB_TITLE,
            HuntConfigKeys.HEAD_CLICK_TITLE_FADE_IN, HuntConfigKeys.HEAD_CLICK_TITLE_STAY,
            HuntConfigKeys.HEAD_CLICK_TITLE_FADE_OUT, HuntConfigKeys.HEAD_CLICK_SOUND_NOT_OWN,
            HuntConfigKeys.HEAD_CLICK_SOUND_ALREADY_OWN, HuntConfigKeys.HEAD_CLICK_FIREWORK_ENABLED,
            HuntConfigKeys.HEAD_CLICK_COMMANDS, HuntConfigKeys.HEAD_CLICK_PUSH_BACK_ENABLED,
            HuntConfigKeys.HEAD_CLICK_PUSH_BACK_POWER, HuntConfigKeys.HOLOGRAMS_FOUND_ENABLED,
            HuntConfigKeys.HOLOGRAMS_NOT_FOUND_ENABLED, HuntConfigKeys.HOLOGRAMS_FOUND_LINES,
            HuntConfigKeys.HOLOGRAMS_NOT_FOUND_LINES, HuntConfigKeys.HINT_DISTANCE, HuntConfigKeys.HINT_FREQUENCY,
            HuntConfigKeys.PARTICLES_FOUND_ENABLED, HuntConfigKeys.PARTICLES_FOUND_TYPE,
            HuntConfigKeys.PARTICLES_FOUND_AMOUNT, HuntConfigKeys.PARTICLES_NOT_FOUND_ENABLED,
            HuntConfigKeys.PARTICLES_NOT_FOUND_TYPE, HuntConfigKeys.PARTICLES_NOT_FOUND_AMOUNT,
            HuntConfigKeys.TIERED_REWARDS);

    private final PluginProvider pluginProvider;
    private final ConfigService configService;
    private final ServiceRegistry registry;
    private final SchedulerAdapter scheduler;
    private File huntsDir;

    private final Map<String, YamlConfiguration> yamlCache = new ConcurrentHashMap<>();
    private static final long SAVE_DELAY_TICKS = 20L;
    private final Set<String> savePendingHunts = ConcurrentHashMap.newKeySet();
    private final Map<String, Queue<Consumer<YamlConfiguration>>> pendingLocations = new ConcurrentHashMap<>();
    private final HuntFileWriter writer = new HuntFileWriter(huntId -> new File(huntsDir, huntId + ".yml"));
    private final HuntPresets presets;

    // --- Constructor ---

    public HuntConfigService(PluginProvider pluginProvider, ConfigService configService,
                             ServiceRegistry registry, SchedulerAdapter scheduler) {
        this.pluginProvider = pluginProvider;
        this.configService = configService;
        this.registry = registry;
        this.scheduler = scheduler;
        this.presets = new HuntPresets(pluginProvider);

        initialize();
    }

    // --- Instance methods ---

    public void initialize() {
        // A reload must read the hunt files back from disk, so the cache is dropped here. Pending
        // location writes are flushed first: invalidating alone would discard them.
        flush();
        invalidateAllYamlCaches();

        huntsDir = new File(pluginProvider.getDataFolder(), "hunts");
        if (!huntsDir.exists() && !huntsDir.mkdirs()) {
            LogUtil.error("Failed to create hunts directory: {0}", huntsDir.getAbsolutePath());
        }

        if (!isGeneratedHunt()) {
            generateDefaultHunt();
        }
        dropValuesOfConfigYml(new File(huntsDir, DEFAULT + ".yml"));

        presets.install();
    }

    public void flush() {
        for (var entry : yamlCache.entrySet()) {
            String huntId = entry.getKey();
            YamlConfiguration yaml = entry.getValue();

            String content;
            long revision;
            synchronized (yaml) {
                if (!writer.hasUnsavedChanges(huntId)) {
                    continue;
                }
                revision = writer.revisionOf(huntId);
                applyPendingLocations(huntId, yaml);
                content = yaml.saveToString();
            }

            writer.write(huntId, content, revision);
        }

        savePendingHunts.clear();
    }

    public List<HBHunt> loadHunts() {
        List<HBHunt> hunts = new ArrayList<>();
        File[] files = huntsDir.listFiles((dir, name) -> name.endsWith(".yml"));
        if (files == null) {
            return hunts;
        }

        for (File file : files) {
            try {
                HBHunt hunt = loadHunt(file);
                if (hunt != null) {
                    hunts.add(hunt);
                }
            } catch (Exception e) {
                LogUtil.error("Failed to load hunt file {0}: {1}", file.getName(), e.getMessage());
            }
        }

        return hunts;
    }

    public HBHunt loadHunt(File file) {
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);

        String id = yaml.getString("id");
        if (id == null || id.isEmpty()) {
            LogUtil.warning("Hunt file {0} has no 'id' field, skipping.", file.getName());
            return null;
        }

        return loadHunt(yaml, id);
    }

    public List<String> presetNames() {
        return presets.names();
    }

    public List<HuntPreset> presets() {
        return presets.all();
    }

    public HuntPreset preset(String presetName) {
        return presets.find(presetName);
    }

    public HBHunt previewPreset(String presetName, String huntId, String displayName) {
        YamlConfiguration yaml = presetYaml(presetName, huntId, displayName);
        return yaml == null ? null : loadHunt(yaml, huntId, false);
    }

    public HBHunt createFromPreset(String presetName, String huntId, String displayName) {
        YamlConfiguration yaml = presetYaml(presetName, huntId, displayName);
        if (yaml == null) {
            return null;
        }

        HBHunt hunt = loadHunt(yaml, huntId);
        yamlCache.put(huntId, yaml);
        return hunt;
    }

    private YamlConfiguration presetYaml(String presetName, String huntId, String displayName) {
        YamlConfiguration yaml = presets.hunt(presetName);
        if (yaml != null) {
            yaml.set("id", huntId);
            yaml.set(DISPLAY_NAME, displayName);
            yaml.set(STATE, HuntState.ACTIVE.name());
        }
        return yaml;
    }

    private HBHunt loadHunt(YamlConfiguration yaml, String id) {
        return loadHunt(yaml, id, true);
    }

    private HBHunt loadHunt(YamlConfiguration yaml, String id, boolean registered) {
        String displayName = yaml.getString(DISPLAY_NAME, id);
        HuntState state = HuntState.of(yaml.getString(STATE, "ACTIVE"));
        int priority = yaml.getInt(PRIORITY, 1);
        String icon = yaml.getString("icon", "CHEST_MINECART");

        HBHunt hunt = new HBHunt(configService, id, displayName, state, priority, icon);

        List<Behavior> behaviors = loadBehaviors(yaml);
        hunt.setBehaviors(behaviors);

        boolean hasRequirements = yaml.contains(REQUIREMENTS);
        RequirementSet requirements = RequirementSet.fromSection(
                registry, yaml.getConfigurationSection(REQUIREMENTS));

        boolean hadLegacyZone = yaml.contains("behaviors.zone");
        if (hadLegacyZone) {
            if (hasRequirements && registered) {
                LogUtil.warning("Hunt {0}: the leftover bounded zone was dropped, "
                        + "the requirements section takes precedence.", id);
            } else {
                requirements = migrateLegacyZone(yaml, id);
            }
        }

        hunt.setRequirements(requirements);
        if (registered && behaviors.stream().anyMatch(b -> b instanceof SpawnBehavior spawn && spawn.placement() == SpawnBehavior.Placement.AREA)
                && SpawnBehavior.areaOf(hunt) == null) {
            LogUtil.warning("Hunt {0}: heads spawning in the area need an area requirement, no head will appear.", id);
        }

        HuntConfig huntConfig = loadHuntConfig(yaml);
        hunt.setConfig(huntConfig);

        if (hadLegacyZone && registered) {
            yamlCache.put(id, yaml);
            saveHunt(hunt);
        }

        return hunt;
    }

    private RequirementSet migrateLegacyZone(YamlConfiguration yaml, String huntId) {
        ConfigurationSection zone = yaml.getConfigurationSection("behaviors.zone");
        if (zone == null) {
            LogUtil.warning("Hunt {0}: the bounded zone is not a section, it was dropped.", huntId);
            return new RequirementSet(registry);
        }

        AreaRequirement area = AreaRequirement.fromConfig(registry, zone);
        if (area != null && area.isComplete()) {
            LogUtil.success("Hunt {0}: the bounded zone became an area requirement.", huntId);
            return new RequirementSet(registry, RequirementMode.ALL, List.of(area));
        }

        LogUtil.warning("Hunt {0}: the bounded zone could not be read, it was carried over as is.", huntId);

        Map<String, Object> raw = RequirementSet.snapshot(zone);
        raw.put("type", RequirementType.AREA.getId());

        return new RequirementSet(registry, RequirementMode.ALL, List.of(), List.of(raw));
    }

    public void saveHunt(HBHunt hunt) {
        YamlConfiguration yaml = getOrCreateHuntYaml(hunt.getId());
        String content;
        long revision;

        synchronized (yaml) {
            yaml.set("id", hunt.getId());
            yaml.set(DISPLAY_NAME, hunt.getDisplayName());
            yaml.set(STATE, hunt.getState().name());
            yaml.set(PRIORITY, hunt.getPriority());
            yaml.set("icon", hunt.getIcon());

            saveBehaviors(yaml, hunt.getBehaviors());
            saveRequirements(yaml, hunt.getRequirements());
            saveHuntConfig(yaml, hunt.getConfig());

            revision = writer.markChanged(hunt.getId());
            applyPendingLocations(hunt.getId(), yaml);
            content = yaml.saveToString();
        }

        writer.write(hunt.getId(), content, revision);
    }

    private boolean isGeneratedHunt() {
        File file = new File(huntsDir, HuntConfigService.DEFAULT + ".yml");
        if (!file.exists()) {
            return false;
        }

        var yaml = YamlFiles.loadOrNull(file);
        return yaml == null || yaml.contains("id");
    }

    public boolean huntFileExists(String huntId) {
        return new File(huntsDir, huntId + ".yml").exists();
    }

    public void deleteHuntFile(String huntId) {
        yamlCache.remove(huntId);
        pendingLocations.remove(huntId);
        savePendingHunts.remove(huntId);
        writer.forget(huntId);

        File file = new File(huntsDir, huntId + ".yml");
        try {
            Files.deleteIfExists(file.toPath());
        } catch (IOException e) {
            LogUtil.error("Failed to delete hunt file {0}", file.getName());
        }
    }

    public void migrateLocationsFromLegacy(File locationFile) {
        if (locationFile == null || !locationFile.exists()) {
            return;
        }

        LogUtil.info("Migrating locations.yml to default hunt YAML file...");

        YamlConfiguration legacyYaml = YamlConfiguration.loadConfiguration(locationFile);
        var locationsSection = legacyYaml.getConfigurationSection("locations");
        if (locationsSection == null) {
            LogUtil.info("No locations found in locations.yml, skipping migration.");
            renameLegacyFile(locationFile);
            return;
        }

        File huntFile = new File(huntsDir, "default.yml");
        YamlConfiguration huntYaml = YamlConfiguration.loadConfiguration(huntFile);

        int migrated = 0;
        for (String uuidStr : locationsSection.getKeys(false)) {
            try {
                UUID headUuid = UUID.fromString(uuidStr);
                var headLocation = HeadLocation.fromConfig(legacyYaml, headUuid, DEFAULT);
                headLocation.saveInConfig(huntYaml);
                migrated++;
            } catch (Exception e) {
                LogUtil.error("Failed to migrate head {0}: {1}", uuidStr, e.getMessage());
            }
        }

        try {
            huntYaml.save(huntFile);
        } catch (IOException e) {
            LogUtil.error("Failed to save default hunt file after migration: {0}", e.getMessage());
        }

        renameLegacyFile(locationFile);
        invalidateAllYamlCaches();
        LogUtil.success("Migration complete: {0} head(s) migrated to default hunt.", migrated);
    }

    private void renameLegacyFile(File locationFile) {
        File migrated = new File(locationFile.getParent(), "locations.yml.migrated");
        if (!locationFile.renameTo(migrated)) {
            LogUtil.error("Failed to rename locations.yml to locations.yml.migrated");
        }
    }

    public void generateDefaultHunt() {
        File dir = new File(pluginProvider.getDataFolder(), "hunts");
        if (!dir.exists() && !dir.mkdirs()) {
            LogUtil.error("Failed to create hunts directory: {0}", dir.getAbsolutePath());
        }

        File defaultFile = new File(dir, "default.yml");
        if (isGeneratedHunt()) {
            return;
        }

        LogUtil.info("Generating hunts/default.yml...");

        YamlConfiguration yaml = new YamlConfiguration();

        yaml.set("id", DEFAULT);
        yaml.set(DISPLAY_NAME, "Default");
        yaml.set(STATE, "ACTIVE");
        yaml.set(PRIORITY, 0);
        yaml.set("icon", "CHEST_MINECART");

        yaml.createSection("behaviors.free");

        if (defaultFile.exists()) {
            yaml = keepExistingValues(YamlConfiguration.loadConfiguration(defaultFile), yaml);
        }

        try {
            yaml.save(defaultFile);
            LogUtil.success("hunts/default.yml generated successfully.");
        } catch (IOException e) {
            LogUtil.error("Failed to generate hunts/default.yml: {0}", e.getMessage());
        }
    }

    private static YamlConfiguration keepExistingValues(YamlConfiguration existing, YamlConfiguration generated) {
        existing.set("id", DEFAULT);
        for (String key : generated.getKeys(true)) {
            if (existing.contains(key) || key.startsWith(BEHAVIORS) && existing.contains(BEHAVIORS)) {
                continue;
            }
            if (!generated.isConfigurationSection(key)) {
                existing.set(key, generated.get(key));
            } else if (generated.getConfigurationSection(key).getKeys(false).isEmpty()) {
                existing.createSection(key);
            }
        }
        return existing;
    }

    private void dropValuesOfConfigYml(File file) {
        var migrations = new Migrations(pluginProvider.getDataFolder());
        if (migrations.isDone(DEFAULT_INHERITS_CONFIG)) {
            return;
        }

        var yaml = file.exists() ? YamlFiles.loadOrNull(file) : new YamlConfiguration();
        if (yaml == null) {
            return;
        }

        int dropped = 0;
        for (HuntSetting<?> setting : COPIED_FROM_CONFIG_YML) {
            if (yaml.contains(CONFIG + setting.path()) && isValueOfConfigYml(yaml, setting)) {
                yaml.set(CONFIG + setting.path(), null);
                dropped++;
            }
        }

        if (dropped > 0) {
            removeEmptySections(yaml.getConfigurationSection(CONFIG_SECTION));
            try {
                yaml.save(file);
                LogUtil.info("The default hunt now follows config.yml for {0} setting(s) it had copied.", dropped);
            } catch (IOException e) {
                LogUtil.error("Failed to update hunts/default.yml: {0}", e.getMessage());
                return;
            }
        }
        migrations.markDone(DEFAULT_INHERITS_CONFIG);
    }

    private <T> boolean isValueOfConfigYml(YamlConfiguration yaml, HuntSetting<T> setting) {
        return Objects.equals(setting.codec().read(yaml, CONFIG + setting.path()), setting.globalValue(configService));
    }

    // --- Location management ---

    public List<HeadLocation> loadLocationsFromHunt(String huntId) {
        List<HeadLocation> locations = new ArrayList<>();
        YamlConfiguration yaml = getOrLoadHuntYaml(huntId);
        if (yaml == null) {
            return locations;
        }

        synchronized (yaml) {
            applyPendingLocations(huntId, yaml);
            ConfigurationSection section = yaml.getConfigurationSection("locations");
            if (section == null) {
                return locations;
            }

            for (String uuid : section.getKeys(false)) {
                try {
                    UUID headUuid = UUID.fromString(uuid);
                    HeadLocation headLoc = HeadLocation.fromConfig(yaml, headUuid, huntId);
                    locations.add(headLoc);
                } catch (Exception e) {
                    LogUtil.error("Cannot deserialize location {0} in hunt {1}: {2}", uuid, huntId, e.getMessage());
                }
            }
        }

        return locations;
    }

    public void saveLocationInHunt(String huntId, HeadLocation headLocation) {
        YamlConfiguration yaml = getOrLoadHuntYaml(huntId);
        if (yaml == null) {
            LogUtil.error("Cannot save location in hunt {0}: hunt file not found.", huntId);
            return;
        }

        enqueueLocation(huntId, headLocation::saveInConfig);
        debouncedSave(huntId, yaml);
    }

    public void removeLocationFromHunt(String huntId, UUID headUuid) {
        YamlConfiguration yaml = getOrLoadHuntYaml(huntId);
        if (yaml == null) {
            return;
        }

        enqueueLocation(huntId, target -> target.set("locations." + headUuid, null));
        debouncedSave(huntId, yaml);
    }

    private void enqueueLocation(String huntId, Consumer<YamlConfiguration> change) {
        pendingLocations.computeIfAbsent(huntId, id -> new ConcurrentLinkedQueue<>()).add(change);
        writer.markChanged(huntId);
    }

    private void applyPendingLocations(String huntId, YamlConfiguration yaml) {
        var changes = pendingLocations.get(huntId);
        if (changes == null) {
            return;
        }

        Consumer<YamlConfiguration> change;
        while ((change = changes.poll()) != null) {
            change.accept(yaml);
        }
    }

    private YamlConfiguration getOrLoadHuntYaml(String huntId) {
        return yamlCache.computeIfAbsent(huntId, id -> {
            File file = new File(huntsDir, id + ".yml");
            if (!file.exists()) {
                return null;
            }
            return YamlConfiguration.loadConfiguration(file);
        });
    }

    private YamlConfiguration getOrCreateHuntYaml(String huntId) {
        return yamlCache.computeIfAbsent(huntId, id -> {
            File file = new File(huntsDir, id + ".yml");
            if (!file.exists()) {
                return new YamlConfiguration();
            }
            return YamlConfiguration.loadConfiguration(file);
        });
    }

    public void invalidateAllYamlCaches() {
        yamlCache.clear();
        pendingLocations.clear();
    }

    private void debouncedSave(String huntId, YamlConfiguration yaml) {
        if (!savePendingHunts.add(huntId)) {
            return;
        }

        scheduler.runTaskLater(() -> {
            savePendingHunts.remove(huntId);

            // Superseded since it was queued: either the hunt was deleted, or initialize() flushed
            // this write and dropped the cache. Only the former loses data worth reporting.
            if (yamlCache.get(huntId) != yaml) {
                if (!huntFileExists(huntId)) {
                    LogUtil.warning("Dropped a pending save for hunt {0}: the hunt was deleted.", huntId);
                }
                return;
            }

            scheduler.runTaskAsync(() -> {
                if (yamlCache.get(huntId) != yaml) {
                    return;
                }

                String content;
                long revision;
                synchronized (yaml) {
                    revision = writer.revisionOf(huntId);
                    applyPendingLocations(huntId, yaml);
                    content = yaml.saveToString();
                }
                writer.write(huntId, content, revision);
            });
        }, SAVE_DELAY_TICKS);
    }

    // --- Private helpers ---

    private List<Behavior> loadBehaviors(YamlConfiguration yaml) {
        List<Behavior> behaviors = new ArrayList<>();

        ConfigurationSection section = yaml.getConfigurationSection(BEHAVIORS);
        if (section == null) {
            return behaviors;
        }

        for (String type : section.getKeys(false)) {
            if ("zone".equalsIgnoreCase(type)) {
                continue;
            }

            ConfigurationSection behaviorSection = section.getConfigurationSection(type);
            behaviors.add(Behavior.fromConfig(type, registry, behaviorSection));
        }

        if (behaviors.stream().anyMatch(SpawnBehavior.class::isInstance)
                && behaviors.removeIf(OrderedBehavior.class::isInstance)) {
            LogUtil.warning("Hunt {0}: the ordered behavior cannot be combined with spawned heads, it was ignored.",
                    yaml.getString("id"));
        }

        return behaviors;
    }

    private void saveRequirements(YamlConfiguration yaml, RequirementSet requirements) {
        yaml.set(REQUIREMENTS, null);

        if (requirements == null || (requirements.isEmpty() && requirements.getPreserved().isEmpty())) {
            return;
        }

        requirements.saveTo(yaml.createSection(REQUIREMENTS));
    }

    private void saveBehaviors(YamlConfiguration yaml, List<Behavior> behaviors) {
        yaml.set(BEHAVIORS, null);

        for (Behavior behavior : behaviors) {
            behavior.saveTo(yaml.createSection("behaviors." + behavior.getId()));
        }
    }

    private HuntConfig loadHuntConfig(YamlConfiguration yaml) {
        HuntConfig hc = new HuntConfig(configService);
        for (HuntSetting<?> setting : HuntConfigKeys.ALL) {
            readSetting(yaml, hc, setting);
        }
        return hc;
    }

    private static <T> void readSetting(YamlConfiguration yaml, HuntConfig hc, HuntSetting<T> setting) {
        if (yaml.contains(CONFIG + setting.path())) {
            hc.set(setting, setting.codec().read(yaml, CONFIG + setting.path()));
        }
    }

    private static void saveHuntConfig(YamlConfiguration yaml, HuntConfig hc) {
        for (HuntSetting<?> setting : HuntConfigKeys.ALL) {
            writeSetting(yaml, hc, setting);
        }
        removeEmptySections(yaml.getConfigurationSection(CONFIG_SECTION));
    }

    private static <T> void writeSetting(YamlConfiguration yaml, HuntConfig hc, HuntSetting<T> setting) {
        T value = hc.override(setting);
        if (value == null) {
            yaml.set(CONFIG + setting.path(), null);
        } else {
            setting.codec().write(yaml, CONFIG + setting.path(), value);
        }
    }

    private static void removeEmptySections(ConfigurationSection section) {
        if (section == null) {
            return;
        }
        for (String key : section.getKeys(false)) {
            var child = section.getConfigurationSection(key);
            if (child != null) {
                removeEmptySections(child);
                if (child.getKeys(false).isEmpty()) {
                    section.set(key, null);
                }
            }
        }
    }
}
