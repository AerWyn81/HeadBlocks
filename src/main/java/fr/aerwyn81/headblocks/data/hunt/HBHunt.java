package fr.aerwyn81.headblocks.data.hunt;

import fr.aerwyn81.headblocks.data.HeadLocation;
import fr.aerwyn81.headblocks.data.hunt.behavior.Behavior;
import fr.aerwyn81.headblocks.data.hunt.behavior.BehaviorResult;
import fr.aerwyn81.headblocks.data.hunt.behavior.FreeBehavior;
import fr.aerwyn81.headblocks.data.hunt.behavior.SpawnBehavior;
import fr.aerwyn81.headblocks.data.hunt.behavior.spawn.SpawnOptions;
import fr.aerwyn81.headblocks.data.hunt.requirement.RequirementResult;
import fr.aerwyn81.headblocks.data.hunt.requirement.RequirementSet;
import fr.aerwyn81.headblocks.data.hunt.setting.HuntConfigKeys;
import fr.aerwyn81.headblocks.services.ConfigService;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

public class HBHunt {
    public static final String DEFAULT_ID = "default";

    private final String id;
    private final ConfigService configService;
    private String displayName;
    private HuntState state;
    private int priority;
    private String icon;
    private List<Behavior> behaviors;
    private RequirementSet requirements;
    private HuntConfig config;
    private final Set<UUID> headUUIDs;
    private final AtomicInteger headsVersion = new AtomicInteger();

    public HBHunt(ConfigService configService, String id, String displayName, HuntState state, int priority, String icon) {
        this.id = id;
        this.configService = configService;
        this.displayName = displayName;
        this.state = state;
        this.priority = priority;
        this.icon = icon;
        this.behaviors = new ArrayList<>();
        this.behaviors.add(new FreeBehavior());
        this.requirements = RequirementSet.empty();
        this.config = new HuntConfig(configService);
        this.headUUIDs = ConcurrentHashMap.newKeySet();
    }

    // --- Core identity ---

    public String getId() {
        return id;
    }

    public String getDisplayName() {
        return displayName;
    }

    public void setDisplayName(String displayName) {
        this.displayName = displayName;
    }

    // --- State ---

    public HuntState getState() {
        return state;
    }

    public void setState(HuntState state) {
        this.state = state;
    }

    public boolean isActive() {
        return state == HuntState.ACTIVE;
    }

    // --- Priority ---

    public int getPriority() {
        return priority;
    }

    public void setPriority(int priority) {
        this.priority = priority;
    }

    // --- Icon ---

    public String getIcon() {
        return icon;
    }

    public void setIcon(String icon) {
        this.icon = icon;
    }

    public Material getIconMaterial() {
        try {
            return Material.valueOf(icon.toUpperCase());
        } catch (Exception e) {
            return Material.CHEST_MINECART;
        }
    }

    // --- Behaviors ---

    public List<Behavior> getBehaviors() {
        return behaviors;
    }

    public void setBehaviors(List<Behavior> behaviors) {
        this.behaviors = behaviors != null && !behaviors.isEmpty() ? behaviors : List.of(new FreeBehavior());
    }

    /**
     * Evaluates only access-gate behaviors (e.g., scheduled).
     * These gate the entire hunt availability and should be checked before the "already found" check.
     */
    public BehaviorResult evaluateAccessGates(Player player, HeadLocation head) {
        for (Behavior behavior : behaviors) {
            if (behavior.isAccessGate()) {
                BehaviorResult result = behavior.canPlayerClick(player, head, this);
                if (!result.allowed()) {
                    return result;
                }
            }
        }
        return BehaviorResult.allow();
    }

    /**
     * Evaluates all behaviors in chain.
     * If any behavior denies the click, the chain stops and the deny result is returned.
     */
    public BehaviorResult evaluateBehaviors(Player player, HeadLocation head) {
        for (Behavior behavior : behaviors) {
            BehaviorResult result = behavior.canPlayerClick(player, head, this);
            if (!result.allowed()) {
                return result;
            }
        }
        return BehaviorResult.allow();
    }

    public BehaviorResult commitBehaviors(Player player, HeadLocation head) {
        for (Behavior behavior : behaviors) {
            BehaviorResult result = behavior.tryCommit(player, head, this);
            if (!result.allowed()) {
                return result;
            }
        }
        return BehaviorResult.allow();
    }

    public boolean assigns(UUID playerUuid, UUID headUuid) {
        for (Behavior behavior : behaviors) {
            if (!behavior.assigns(playerUuid, headUuid, this)) {
                return false;
            }
        }
        return true;
    }

    public boolean hidesFoundHeads() {
        return getConfig().get(HuntConfigKeys.HIDE_FOUND_HEADS) || behaviors.stream().anyMatch(Behavior::hidesFoundHeads);
    }

    // --- Requirements ---

    public RequirementSet getRequirements() {
        return requirements;
    }

    public void setRequirements(RequirementSet requirements) {
        this.requirements = requirements != null ? requirements : RequirementSet.empty();
    }

    public RequirementResult evaluateRequirements(Player player, HeadLocation head) {
        return requirements.evaluate(player, head, this);
    }

    /**
     * Notifies all behaviors that a head was found.
     */
    public void notifyHeadFound(Player player, HeadLocation head) {
        for (Behavior behavior : behaviors) {
            behavior.onHeadFound(player, head, this);
        }
    }

    // --- Config ---

    public HuntConfig getConfig() {
        return config;
    }

    public void setConfig(HuntConfig config) {
        this.config = config != null ? config : new HuntConfig(configService);
    }

    // --- Head management ---

    public Set<UUID> getHeadUUIDs() {
        return Collections.unmodifiableSet(headUUIDs);
    }

    public int getHeadCount() {
        return headUUIDs.size();
    }

    public int getTargetCount() {
        for (Behavior behavior : behaviors) {
            OptionalInt target = behavior.targetCount(this);
            if (target.isPresent()) {
                return target.getAsInt();
            }
        }
        return headUUIDs.size();
    }

    public boolean scoresPoints() {
        return behaviors.stream().anyMatch(behavior -> behavior instanceof SpawnBehavior spawn
                && spawn.options().scoring() == SpawnOptions.Scoring.POINTS);
    }

    public boolean isValid() {
        return getTargetCount() > 0;
    }

    public boolean containsHead(UUID headUUID) {
        return headUUIDs.contains(headUUID);
    }

    public void addHead(UUID headUUID) {
        if (headUUIDs.add(headUUID)) {
            headsVersion.incrementAndGet();
        }
    }

    public void removeHead(UUID headUUID) {
        if (headUUIDs.remove(headUUID)) {
            headsVersion.incrementAndGet();
        }
    }

    public void clearHeads() {
        headUUIDs.clear();
        headsVersion.incrementAndGet();
    }

    public int getHeadsVersion() {
        return headsVersion.get();
    }

    // --- Utility ---

    public boolean isDefault() {
        return DEFAULT_ID.equals(id);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        HBHunt hunt = (HBHunt) o;
        return id.equals(hunt.id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }

    @Override
    public String toString() {
        return "Hunt{id='" + id + "', name='" + displayName + "', state=" + state + ", heads=" + headUUIDs.size() + "}";
    }
}
