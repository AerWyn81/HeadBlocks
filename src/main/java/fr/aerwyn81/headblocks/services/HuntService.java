package fr.aerwyn81.headblocks.services;

import fr.aerwyn81.headblocks.api.events.HuntStateChangeEvent;
import fr.aerwyn81.headblocks.data.HeadLocation;
import fr.aerwyn81.headblocks.data.hunt.HBHunt;
import fr.aerwyn81.headblocks.data.hunt.HuntConfig;
import fr.aerwyn81.headblocks.data.hunt.HuntState;
import fr.aerwyn81.headblocks.utils.internal.InternalException;
import fr.aerwyn81.headblocks.utils.internal.LogUtil;
import org.bukkit.Bukkit;

import java.util.*;
import java.util.function.Consumer;
import java.util.stream.Collectors;

public class HuntService {
    private final ConfigService configService;
    private final HuntConfigService huntConfigService;
    private final StorageService storageService;

    private final Map<String, HBHunt> huntsById = new LinkedHashMap<>();
    private final Map<UUID, String> selectedHunt = new HashMap<>();
    private long knownHuntVersion = 0;
    private final List<Consumer<HeadLocation>> transferListeners = new ArrayList<>();
    private final List<Consumer<HBHunt>> stateListeners = new ArrayList<>();

    // --- Constructor ---

    public HuntService(ConfigService configService, HuntConfigService huntConfigService, StorageService storageService) {
        this.configService = configService;
        this.huntConfigService = huntConfigService;
        this.storageService = storageService;

        initialize();
    }

    // --- Instance methods ---

    public void initialize() {
        huntsById.clear();

        List<HBHunt> fileHunts = huntConfigService.loadHunts();

        boolean hasDefault = fileHunts.stream().anyMatch(HBHunt::isDefault);
        if (!hasDefault) {
            HBHunt defaultHunt = createDefaultHunt();
            fileHunts.add(0, defaultHunt);
        }

        for (HBHunt hunt : fileHunts) {
            huntsById.put(hunt.getId(), hunt);
        }
        selectedHunt.values().removeIf(huntId -> !huntsById.containsKey(huntId));

        syncHuntsWithDb();

        knownHuntVersion = storageService.getHuntVersion();

        LogUtil.success("Loaded {0} hunt(s): [{1}]", huntsById.size(),
                huntsById.values().stream().map(HBHunt::getId).collect(Collectors.joining(", ")));
    }

    private HBHunt createDefaultHunt() {
        HBHunt hunt = new HBHunt(configService, HBHunt.DEFAULT_ID, "Default", HuntState.ACTIVE, 0, "PLAYER_HEAD");
        huntConfigService.saveHunt(hunt);
        return hunt;
    }

    private void syncHuntsWithDb() {
        try {
            Set<String> dbHuntIds = new HashSet<>();
            for (String[] row : storageService.getHuntsFromDb()) {
                dbHuntIds.add(row[0]);
            }

            for (HBHunt hunt : huntsById.values()) {
                if (!dbHuntIds.contains(hunt.getId())) {
                    storageService.createHuntInDb(hunt.getId(), hunt.getDisplayName(), hunt.getState().name());
                }
            }
        } catch (Exception e) {
            LogUtil.error("Failed to sync hunts with database: {0}", e.getMessage());
        }
    }

    // --- Getters ---

    public HBHunt getHuntById(String huntId) {
        return huntsById.get(huntId);
    }

    public HBHunt getDefaultHunt() {
        return huntsById.values().stream()
                .filter(HBHunt::isDefault)
                .findFirst()
                .orElse(null);
    }

    public Collection<HBHunt> getAllHunts() {
        return Collections.unmodifiableCollection(huntsById.values());
    }

    public List<HBHunt> getActiveHunts() {
        return huntsById.values().stream()
                .filter(HBHunt::isActive)
                .toList();
    }

    public boolean isMultiHunt() {
        return huntsById.size() > 1;
    }

    public boolean huntExists(String huntId) {
        return huntsById.containsKey(huntId);
    }

    public int getHuntCount() {
        return huntsById.size();
    }

    // --- Runtime mutation ---

    public void registerHunt(HBHunt hunt) {
        huntsById.put(hunt.getId(), hunt);
    }

    public void unregisterHunt(String huntId) {
        huntsById.remove(huntId);
        selectedHunt.values().removeIf(huntId::equals);
        TimedRunManager.leaveAllForHunt(huntId);
        AreaRunManager.clearAllForHunt(huntId);
    }

    public void changeState(HBHunt hunt, HuntState state) throws InternalException {
        hunt.setState(state);
        huntConfigService.saveHunt(hunt);
        storageService.updateHuntStateInDb(hunt.getId(), state.name());
        storageService.incrementHuntVersion();

        stateListeners.forEach(listener -> listener.accept(hunt));
    }

    public boolean switchState(HBHunt hunt, HuntState state) throws InternalException {
        HuntStateChangeEvent stateEvent = new HuntStateChangeEvent(hunt, hunt.getState(), state);
        Bukkit.getPluginManager().callEvent(stateEvent);
        if (stateEvent.isCancelled()) {
            return false;
        }

        changeState(hunt, state);
        return true;
    }

    public void onStateChanged(Consumer<HBHunt> listener) {
        stateListeners.add(listener);
    }

    public List<String> getHuntNames() {
        return new ArrayList<>(huntsById.keySet());
    }

    // --- Session-based selected hunt ---

    public void setSelectedHunt(UUID playerUUID, String huntId) {
        selectedHunt.put(playerUUID, huntId);
    }

    public String getSelectedHunt(UUID playerUUID) {
        String huntId = selectedHunt.get(playerUUID);
        if (huntId != null && huntsById.containsKey(huntId)) {
            return huntId;
        }

        HBHunt defaultHunt = getDefaultHunt();
        return defaultHunt != null ? defaultHunt.getId() : HBHunt.DEFAULT_ID;
    }

    public HuntConfig configOf(String huntId) {
        HBHunt hunt = huntId == null ? null : huntsById.get(huntId);
        return hunt != null ? hunt.getConfig() : new HuntConfig(configService);
    }

    public void clearSelectedHunt(UUID playerUUID) {
        selectedHunt.remove(playerUUID);
    }

    public void forgetPlayer(UUID playerUUID) {
        clearSelectedHunt(playerUUID);
        huntsById.values().forEach(hunt -> hunt.getBehaviors().forEach(behavior -> behavior.forget(playerUUID)));
    }

    // --- Head transfer ---

    public void transferHead(HeadLocation headLocation, String toHuntId) {
        HBHunt toHunt = huntsById.get(toHuntId);
        if (toHunt == null) {
            throw new IllegalArgumentException("Target hunt not found: " + toHuntId);
        }

        // Remove from source hunt
        String sourceHuntId = headLocation.getHuntId();
        HBHunt sourceHunt = huntsById.get(sourceHuntId);
        if (sourceHunt != null) {
            sourceHunt.removeHead(headLocation.getUuid());
        }
        huntConfigService.removeLocationFromHunt(sourceHuntId, headLocation.getUuid());

        // Add to target hunt
        headLocation.setHuntId(toHuntId);
        toHunt.addHead(headLocation.getUuid());
        huntConfigService.saveLocationInHunt(toHuntId, headLocation);

        storageService.incrementHuntVersion();

        transferListeners.forEach(listener -> listener.accept(headLocation));
    }

    public void onHeadTransferred(Consumer<HeadLocation> listener) {
        transferListeners.add(listener);
    }

    public void checkRemoteChanges() {
        try {
            long remoteVersion = storageService.getHuntVersion();
            if (remoteVersion != knownHuntVersion) {
                LogUtil.info("Hunt version changed ({0} -> {1}), re-syncing hunts...", knownHuntVersion, remoteVersion);
                var heads = new HashMap<String, List<UUID>>();
                huntsById.values().forEach(hunt -> heads.put(hunt.getId(), List.copyOf(hunt.getHeadUUIDs())));
                initialize();
                heads.forEach((huntId, uuids) -> {
                    var hunt = huntsById.get(huntId);
                    if (hunt != null) {
                        uuids.forEach(hunt::addHead);
                    }
                });
            }
        } catch (Exception e) {
            LogUtil.error("Failed to check remote hunt version: {0}", e.getMessage());
        }
    }

}
