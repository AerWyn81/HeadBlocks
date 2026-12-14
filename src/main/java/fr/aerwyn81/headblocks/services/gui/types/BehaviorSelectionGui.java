package fr.aerwyn81.headblocks.services.gui.types;

import fr.aerwyn81.headblocks.ServiceRegistry;
import fr.aerwyn81.headblocks.api.events.HuntCreateEvent;
import fr.aerwyn81.headblocks.data.hunt.HBHunt;
import fr.aerwyn81.headblocks.data.hunt.HuntConfig;
import fr.aerwyn81.headblocks.data.hunt.HuntState;
import fr.aerwyn81.headblocks.data.hunt.behavior.*;
import fr.aerwyn81.headblocks.data.hunt.behavior.schedule.ScheduleMode;
import fr.aerwyn81.headblocks.data.hunt.behavior.spawn.SpawnDraft;
import fr.aerwyn81.headblocks.data.hunt.requirement.RequirementSet;
import fr.aerwyn81.headblocks.data.hunt.requirement.types.AreaRequirement;
import fr.aerwyn81.headblocks.data.hunt.setting.HuntConfigKeys;
import fr.aerwyn81.headblocks.data.hunt.setting.HuntSetting;
import fr.aerwyn81.headblocks.utils.bukkit.ItemBuilder;
import fr.aerwyn81.headblocks.utils.gui.HBMenu;
import fr.aerwyn81.headblocks.utils.gui.ItemGUI;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.IntStream;

public class BehaviorSelectionGui {
    private static final String HUNT_PLACEHOLDER = "%hunt%";
    private static final String PRESET_PLACEHOLDER = "%preset%";

    private static final String ORDERED = "ordered";
    private static final String SCHEDULED = "scheduled";
    private static final String TIMED = "timed";

    private final ServiceRegistry registry;
    private final ConcurrentHashMap<UUID, Set<String>> selectedBehaviors = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<UUID, String> pendingHuntNames = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<UUID, RequirementSet> pendingRequirements = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<UUID, SpawnDraft> pendingSpawn = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<UUID, HBHunt> pendingSettings = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<UUID, PresetChoice> pendingPresets = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<UUID, TimedConfigGui.TimedDraft> pendingTimed = new ConcurrentHashMap<>();

    private record PresetChoice(String name, String displayName, HBHunt preview) {
        Optional<Behavior> behavior(String id) {
            return preview.getBehaviors().stream().filter(behavior -> behavior.getId().equals(id)).findFirst();
        }
    }

    public BehaviorSelectionGui(ServiceRegistry registry) {
        this.registry = registry;
    }

    public void open(Player player, String huntName) {
        begin(player, huntName);
        buildAndOpenGui(player);
    }

    void begin(Player player, String huntName) {
        pendingHuntNames.put(player.getUniqueId(), huntName);
        selectedBehaviors.put(player.getUniqueId(), new HashSet<>());
        pendingRequirements.remove(player.getUniqueId());
        pendingSpawn.remove(player.getUniqueId());
        pendingSettings.remove(player.getUniqueId());
        pendingPresets.remove(player.getUniqueId());
        pendingTimed.remove(player.getUniqueId());
        registry.getGuiService().getTimedConfigManager().clearState(player.getUniqueId());
        registry.getGuiService().getScheduledConfigManager().clearState(player.getUniqueId());
    }

    void select(Player player, String behaviorId) {
        toggleBehavior(player, behaviorId);
    }

    HuntConfig draftConfig(Player player) {
        return draftOf(player).getConfig();
    }

    private HBHunt draftOf(Player player) {
        return pendingSettings.computeIfAbsent(player.getUniqueId(), uuid -> {
            var preset = pendingPresets.get(uuid);
            if (preset != null) {
                return preset.preview();
            }
            var name = pendingHuntNames.getOrDefault(uuid, "draft");
            return new HBHunt(registry.getConfigService(), name.toLowerCase(), name, HuntState.ACTIVE, 1, "PLAYER_HEAD");
        });
    }

    public void buildAndOpenGui(Player player) {
        var menu = new HBMenu(registry.getPluginProvider().getJavaPlugin(), registry.getGuiService(),
                registry.getLanguageService().message("Gui.BehaviorSelectionTitle"), false, 3);

        IntStream.range(0, 27).forEach(index -> menu.setItem(0, index,
                new ItemGUI(new ItemBuilder(Material.GRAY_STAINED_GLASS_PANE).setName("§7").toItemStack())));

        Set<String> selected = selectedBehaviors.getOrDefault(player.getUniqueId(), new HashSet<>());

        menu.setItem(0, 10, createBehaviorItem(ORDERED,
                registry.getLanguageService().message("Gui.BehaviorOrderedName"),
                registry.getLanguageService().messageList("Gui.BehaviorOrderedLore"),
                selected.contains(ORDERED)));

        menu.setItem(0, 11, createBehaviorItem(SCHEDULED,
                registry.getLanguageService().message("Gui.BehaviorScheduledName"),
                registry.getLanguageService().messageList("Gui.BehaviorScheduledLore"),
                selected.contains(SCHEDULED)));

        menu.setItem(0, 12, createBehaviorItem(TIMED,
                registry.getLanguageService().message("Gui.BehaviorTimedName"),
                registry.getLanguageService().messageList("Gui.BehaviorTimedLore"),
                selected.contains(TIMED)));

        menu.setItem(0, 13, createBehaviorItem(SpawnBehavior.ID,
                registry.getLanguageService().message("Gui.BehaviorSpawnName"),
                registry.getLanguageService().messageList("Gui.BehaviorSpawnLore"),
                selected.contains(SpawnBehavior.ID)));

        menu.setItem(0, 19, createPresetsItem(player));

        menu.setItem(0, 15, createRequirementsItem(player));

        menu.setItem(0, 16, new ItemGUI(new ItemBuilder(Material.COMPARATOR)
                .setName(registry.getLanguageService().message("Gui.BehaviorSettingsName"))
                .setLore(registry.getLanguageService().messageList("Gui.BehaviorSettingsPagesLore"))
                .toItemStack(), true)
                .addOnClickEvent(event -> openSettings((Player) event.getWhoClicked())));

        menu.setItem(0, 25, new ItemGUI(new ItemBuilder(Material.DIAMOND)
                .setName(registry.getLanguageService().message("Gui.ValidateCreate"))
                .setLore(registry.getLanguageService().messageList("Gui.ValidateCreateLore"))
                .toItemStack(), true)
                .addOnClickEvent(event -> handleValidate((Player) event.getWhoClicked())));

        player.openInventory(menu.getInventory());
    }

    private ItemGUI createPresetsItem(Player player) {
        var ls = registry.getLanguageService();
        var preset = pendingPresets.get(player.getUniqueId());
        List<String> lore = new ArrayList<>(ls.messageList("Gui.BehaviorPresetsLore"));
        if (preset != null) {
            ls.messageList("Gui.BehaviorPresetsLoaded").forEach(line -> lore.add(line.replace(PRESET_PLACEHOLDER, preset.displayName())));
        }

        return new ItemGUI(new ItemBuilder(preset != null ? Material.ENCHANTED_BOOK : Material.KNOWLEDGE_BOOK)
                .setName(ls.message("Gui.BehaviorPresetsName"))
                .setLore(lore)
                .toItemStack(), true)
                .addOnClickEvent(event -> {
                    var clicker = (Player) event.getWhoClicked();
                    if (event.isShiftClick() && event.isRightClick()) {
                        unloadPreset(clicker);
                        buildAndOpenGui(clicker);
                    } else {
                        openPresets(clicker);
                    }
                });
    }

    void unloadPreset(Player player) {
        UUID uuid = player.getUniqueId();
        if (removePreset(uuid) == null) {
            return;
        }

        selectedBehaviors.put(uuid, new HashSet<>());
        pendingSpawn.remove(uuid);
        pendingSettings.remove(uuid);
        pendingTimed.remove(uuid);
        registry.getGuiService().getTimedConfigManager().clearState(uuid);
        registry.getGuiService().getScheduledConfigManager().clearState(uuid);
    }

    private PresetChoice removePreset(UUID uuid) {
        var preset = pendingPresets.remove(uuid);
        if (preset != null && preset.preview().getRequirements() != null) {
            pendingRequirements.remove(uuid, preset.preview().getRequirements());
        }
        return preset;
    }

    private ItemGUI createRequirementsItem(Player player) {
        RequirementSet requirements = pendingRequirements.get(player.getUniqueId());
        int count = requirements != null ? requirements.size() : 0;

        List<String> lore = registry.getLanguageService().messageList("Gui.BehaviorRequirementsLore").stream()
                .map(line -> line.replace("%count%", String.valueOf(count)))
                .toList();

        return new ItemGUI(new ItemBuilder(count > 0 ? Material.WRITTEN_BOOK : Material.BOOK)
                .setName(registry.getLanguageService().message("Gui.BehaviorRequirementsName"))
                .setLore(lore)
                .toItemStack(), true)
                .addOnClickEvent(event -> openRequirements((Player) event.getWhoClicked()));
    }

    private void openRequirements(Player player) {
        UUID uuid = player.getUniqueId();

        registry.getGuiService().getRequirementsGui().open(player, pendingRequirements.get(uuid),
                set -> {
                    if (set == null || set.isEmpty()) {
                        pendingRequirements.remove(uuid);
                    } else {
                        pendingRequirements.put(uuid, set);
                    }
                    buildAndOpenGui(player);
                },
                this::buildAndOpenGui);
    }

    private void openSettings(Player player) {
        var settings = registry.getGuiService().getHuntSettingsMenu();
        settings.openPages(player, settings.forDraft(draftOf(player), this::buildAndOpenGui), this::buildAndOpenGui);
    }

    private void openPresets(Player player) {
        registry.getGuiService().getPresetsGui().open(player, preset -> loadPreset(player, preset), this::buildAndOpenGui);
    }

    private ItemGUI createBehaviorItem(String behaviorId, String name, List<String> lore, boolean isSelected) {
        Material material = isSelected ? Material.LIME_DYE : Material.GRAY_DYE;
        String statusLine = registry.getLanguageService().message(isSelected ? "Gui.BehaviorEnabled" : "Gui.BehaviorDisabled");

        List<String> fullLore = new ArrayList<>(lore);
        fullLore.add("");
        fullLore.add(statusLine);

        return new ItemGUI(new ItemBuilder(material)
                .setName(name)
                .setLore(fullLore)
                .toItemStack(), true)
                .addOnClickEvent(event -> {
                    Player p = (Player) event.getWhoClicked();
                    toggleBehavior(p, behaviorId);
                    buildAndOpenGui(p);
                });
    }

    private void toggleBehavior(Player player, String behaviorId) {
        Set<String> selected = selectedBehaviors.computeIfAbsent(player.getUniqueId(), k -> new HashSet<>());
        if (TIMED.equals(behaviorId)) {
            pendingTimed.remove(player.getUniqueId());
        }
        if (selected.contains(behaviorId)) {
            selected.remove(behaviorId);
            return;
        }

        if (EXCLUSIVE.contains(behaviorId)) {
            selected.removeAll(EXCLUSIVE);
            pendingSpawn.remove(player.getUniqueId());
        }
        selected.add(behaviorId);
    }

    private static final Set<String> EXCLUSIVE = Set.of(ORDERED, SpawnBehavior.ID);

    private boolean hasArea(Player player) {
        var requirements = pendingRequirements.get(player.getUniqueId());
        return requirements != null && requirements.findOrNull(AreaRequirement.class) != null;
    }

    void handleValidate(Player player) {
        Set<String> selected = selectedBehaviors.get(player.getUniqueId());

        if (selected != null && selected.contains(SpawnBehavior.ID)) {
            var draft = pendingSpawn.get(player.getUniqueId());
            if (draft != null && draft.placement == SpawnBehavior.Placement.AREA && !hasArea(player)) {
                player.sendMessage(registry.getLanguageService().message("Messages.SpawnNeedsArea"));
                openRequirements(player);
                return;
            }
        }

        if (selected != null && selected.contains(SpawnBehavior.ID) && !pendingSpawn.containsKey(player.getUniqueId())) {
            var preset = pendingPresets.get(player.getUniqueId());
            var prefill = preset == null ? new SpawnDraft() : preset.behavior(SpawnBehavior.ID)
                    .map(behavior -> SpawnDraft.of((SpawnBehavior) behavior))
                    .orElseGet(SpawnDraft::new);
            registry.getGuiService().getSpawnConfigGui().open(player, prefill,
                    draft -> {
                        pendingSpawn.put(player.getUniqueId(), draft);
                        handleValidate(player);
                    },
                    this::buildAndOpenGui);
            return;
        }

        UUID uuid = player.getUniqueId();
        if (selected != null && selected.contains(TIMED) && !pendingTimed.containsKey(uuid)) {
            registry.getGuiService().getTimedConfigManager().open(player,
                    draft -> {
                        pendingTimed.put(uuid, draft);
                        handleValidate(player);
                    },
                    this::buildAndOpenGui);
            return;
        }

        if (selected != null && selected.contains(SCHEDULED)) {
            registry.getGuiService().getScheduledConfigManager().open(player,
                    mode -> createHunt(player, pendingTimed.get(uuid), mode),
                    this::buildAndOpenGui);
            return;
        }

        createHunt(player, pendingTimed.get(uuid), null);
    }

    private List<Behavior> buildBehaviors(Set<String> selected, TimedConfigGui.TimedDraft timed,
                                          ScheduleMode scheduleMode, SpawnDraft spawnDraft) {
        List<Behavior> behaviors = new ArrayList<>();
        behaviors.add(new FreeBehavior());

        if (selected != null) {
            for (String behaviorId : selected) {
                if (ORDERED.equals(behaviorId)) {
                    behaviors.add(new OrderedBehavior(registry));
                } else if (SCHEDULED.equals(behaviorId)) {
                    behaviors.add(new ScheduledBehavior(registry, scheduleMode));
                } else if (TIMED.equals(behaviorId)) {
                    var draft = timed != null ? timed : new TimedConfigGui.TimedDraft(null, true, 0, false);
                    behaviors.add(new TimedBehavior(registry, draft.plate(), draft.repeatable(), draft.limitSeconds(),
                            draft.resetOnExpire()));
                } else if (SpawnBehavior.ID.equals(behaviorId) && spawnDraft != null) {
                    behaviors.add(spawnDraft.build(registry));
                }
            }
        }
        return behaviors;
    }

    public void createHunt(Player player, TimedConfigGui.TimedDraft timed, ScheduleMode scheduleMode) {
        UUID uuid = player.getUniqueId();
        pendingTimed.remove(uuid);
        String huntName = pendingHuntNames.remove(uuid);
        Set<String> selected = selectedBehaviors.remove(uuid);
        RequirementSet requirements = pendingRequirements.remove(uuid);
        SpawnDraft spawnDraft = pendingSpawn.remove(uuid);
        HBHunt draft = pendingSettings.remove(uuid);
        PresetChoice preset = pendingPresets.remove(uuid);

        if (huntName == null) {
            player.closeInventory();
            return;
        }

        String huntId = huntName.toLowerCase();
        HBHunt hunt = preset == null ? null : registry.getHuntConfigService().createFromPreset(preset.name(), huntId, huntName);
        if (hunt == null) {
            hunt = new HBHunt(registry.getConfigService(), huntId, huntName, HuntState.ACTIVE, 1, "PLAYER_HEAD");
        }
        hunt.setBehaviors(buildBehaviors(selected, timed, scheduleMode, spawnDraft));
        if (preset == null || requirements != null) {
            hunt.setRequirements(requirements);
        }
        if (draft != null) {
            for (var setting : HuntConfigKeys.ALL) {
                copySetting(draft.getConfig(), hunt.getConfig(), setting);
            }
        }

        if (!register(player, hunt)) {
            if (preset != null) {
                registry.getHuntConfigService().deleteHuntFile(huntId);
            }
            return;
        }

        if (spawnDraft != null && spawnDraft.placement == SpawnBehavior.Placement.AREA) {
            registry.getSpawnService().refresh(hunt);
        }

        if (selected != null && selected.contains(ORDERED)) {
            player.sendMessage(registry.getLanguageService().message("Messages.HuntOrderedHint"));
        }

        if (spawnDraft != null && spawnDraft.placement == SpawnBehavior.Placement.POINTS) {
            player.sendMessage(registry.getLanguageService().message("Messages.HuntSpawnPointsHint")
                    .replace(HUNT_PLACEHOLDER, hunt.getId()));
        }
    }

    private static <T> void copySetting(HuntConfig from, HuntConfig to, HuntSetting<T> setting) {
        to.set(setting, from.override(setting));
    }

    private void loadPreset(Player player, String presetName) {
        if (pendingHuntNames.get(player.getUniqueId()) == null) {
            player.closeInventory();
            return;
        }

        usePreset(player, presetName);
        buildAndOpenGui(player);
    }

    boolean usePreset(Player player, String presetName) {
        UUID uuid = player.getUniqueId();
        String huntName = pendingHuntNames.get(uuid);
        if (huntName == null) {
            return false;
        }

        var info = registry.getHuntConfigService().preset(presetName);
        HBHunt preview = info == null ? null : registry.getHuntConfigService().previewPreset(presetName, huntName.toLowerCase(), huntName);
        if (preview == null) {
            player.sendMessage(registry.getLanguageService().message("Messages.HuntPresetNotFound")
                    .replace(PRESET_PLACEHOLDER, presetName)
                    .replace("%presets%", String.join(", ", registry.getHuntConfigService().presetNames())));
            return false;
        }

        var preset = new PresetChoice(presetName, info.displayName(), preview);
        Set<String> selected = new HashSet<>();
        for (String id : List.of(ORDERED, SCHEDULED, TIMED, SpawnBehavior.ID)) {
            if (preset.behavior(id).isPresent()) {
                selected.add(id);
            }
        }

        removePreset(uuid);
        pendingPresets.put(uuid, preset);
        selectedBehaviors.put(uuid, selected);
        pendingSpawn.remove(uuid);
        pendingSettings.remove(uuid);
        pendingTimed.remove(uuid);
        if (preview.getRequirements() != null && !preview.getRequirements().isEmpty()) {
            pendingRequirements.put(uuid, preview.getRequirements());
        }
        var timedGui = registry.getGuiService().getTimedConfigManager();
        var scheduledGui = registry.getGuiService().getScheduledConfigManager();
        timedGui.clearState(uuid);
        scheduledGui.clearState(uuid);
        preset.behavior(TIMED).map(TimedBehavior.class::cast)
                .ifPresent(timed -> timedGui.prefill(uuid,
                        new TimedConfigGui.TimedDraft(null, timed.repeatable(), timed.limitSeconds(), timed.resetOnExpire())));
        preset.behavior(SCHEDULED).map(behavior -> ((ScheduledBehavior) behavior).getScheduleMode())
                .ifPresent(mode -> scheduledGui.prefill(uuid, mode));

        player.sendMessage(registry.getLanguageService().message("Messages.HuntPresetLoaded")
                .replace(PRESET_PLACEHOLDER, info.displayName()));
        return true;
    }

    private boolean register(Player player, HBHunt hunt) {
        HuntCreateEvent createEvent = new HuntCreateEvent(hunt);
        Bukkit.getPluginManager().callEvent(createEvent);
        if (createEvent.isCancelled()) {
            player.closeInventory();
            return false;
        }

        registry.getHuntConfigService().saveHunt(hunt);

        try {
            registry.getStorageService().createHuntInDb(hunt.getId(), hunt.getDisplayName(), hunt.getState().name());
        } catch (Exception e) {
            player.sendMessage(registry.getLanguageService().message("Messages.StorageError"));
            player.closeInventory();
            return false;
        }

        registry.getHuntService().registerHunt(hunt);
        registry.getStorageService().incrementHuntVersion();

        player.closeInventory();

        player.sendMessage(registry.getLanguageService().message("Messages.HuntCreated")
                .replace(HUNT_PLACEHOLDER, hunt.getId())
                .replace("%displayName%", hunt.getDisplayName()));

        registry.getHuntService().setSelectedHunt(player.getUniqueId(), hunt.getId());
        player.sendMessage(registry.getLanguageService().message("Messages.HuntSelected")
                .replace(HUNT_PLACEHOLDER, hunt.getId())
                .replace("%displayName%", hunt.getDisplayName()));
        return true;
    }

    public Set<String> getSelectedBehaviors(UUID playerUuid) {
        return selectedBehaviors.get(playerUuid);
    }

    public void clearState(UUID playerUuid) {
        pendingHuntNames.remove(playerUuid);
        selectedBehaviors.remove(playerUuid);
        pendingRequirements.remove(playerUuid);
        pendingSpawn.remove(playerUuid);
        pendingSettings.remove(playerUuid);
        pendingPresets.remove(playerUuid);
        pendingTimed.remove(playerUuid);
    }
}
