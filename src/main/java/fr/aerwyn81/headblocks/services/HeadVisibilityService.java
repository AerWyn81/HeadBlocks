package fr.aerwyn81.headblocks.services;

import fr.aerwyn81.headblocks.HeadBlocks;
import fr.aerwyn81.headblocks.ServiceRegistry;
import fr.aerwyn81.headblocks.data.HeadLocation;
import fr.aerwyn81.headblocks.data.hunt.HBHunt;
import fr.aerwyn81.headblocks.hooks.HeadHidingPacketListener;
import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

public class HeadVisibilityService {
    private final ServiceRegistry registry;
    private final Map<UUID, Set<UUID>> foundHeads = new ConcurrentHashMap<>();
    private final Map<UUID, Set<UUID>> revealedHeads = new ConcurrentHashMap<>();
    private final AtomicBoolean refreshQueued = new AtomicBoolean();

    public HeadVisibilityService(ServiceRegistry registry) {
        this.registry = registry;
    }

    public void onSpawned(HeadLocation head, List<Entity> entities) {
        if (!isRestricted(head)) {
            return;
        }

        for (var player : Bukkit.getOnlinePlayers()) {
            if (!isVisible(player.getUniqueId(), head)) {
                registry.getScheduler().runNow(player, () -> setVisible(player, head, entities, false));
            }
        }
    }

    public void updateReveal(Player player, HeadLocation head, double distanceSq, int revealDistance) {
        if (revealDistance <= 0) {
            return;
        }

        var revealed = revealedHeads.computeIfAbsent(player.getUniqueId(), uuid -> ConcurrentHashMap.newKeySet());
        boolean changed;
        if (distanceSq <= (double) revealDistance * revealDistance) {
            changed = revealed.add(head.getUuid());
        } else if (distanceSq > (double) (revealDistance + 1) * (revealDistance + 1)) {
            changed = revealed.remove(head.getUuid());
        } else {
            changed = false;
        }

        if (changed) {
            setVisible(player, head, registry.getVisualService().entitiesOf(head), isVisible(player.getUniqueId(), head));
        }
    }

    public void onHeadFound(Player player, HeadLocation head) {
        var found = foundHeads.get(player.getUniqueId());
        if (found != null) {
            found.add(head.getUuid());
        }

        if (registry.getVisualService().isEntityRendered(head)) {
            if (hidesFound(head)) {
                setVisible(player, head, registry.getVisualService().entitiesOf(head), false);
            }
            return;
        }

        var packetHiding = packetHiding();
        if (packetHiding != null && hidesFound(head)) {
            packetHiding.addFoundHead(player, head.getUuid());
        }
    }

    public void onHeadReset(Player player, UUID headUuid) {
        var found = foundHeads.get(player.getUniqueId());
        if (found != null) {
            found.remove(headUuid);
        }

        var packetHiding = packetHiding();
        if (packetHiding != null) {
            packetHiding.removeFoundHead(player, headUuid);
        }

        var head = registry.getHeadService().getHeadByUUID(headUuid);
        if (head != null) {
            setVisible(player, head, registry.getVisualService().entitiesOf(head), isVisible(player.getUniqueId(), head));
        }
    }

    public void onHuntReset(Player player, HBHunt hunt) {
        for (var head : registry.getHeadService().getHeadLocationsForHunt(hunt)) {
            onHeadReset(player, head.getUuid());
        }
    }

    public void onProgressReset(Player player) {
        var found = foundHeads.get(player.getUniqueId());
        if (found != null) {
            found.clear();
        }

        var packetHiding = packetHiding();
        if (packetHiding != null) {
            packetHiding.showAllPreviousHeads(player);
        }

        refreshEntities(player);
    }

    public void onJoin(Player player) {
        var packetHiding = packetHiding();
        if (packetHiding != null) {
            packetHiding.onPlayerJoin(player);
        }

        if (needsFoundHeads()) {
            loadFoundHeads(player);
        } else {
            refreshEntities(player);
        }
    }

    public void refreshHiding() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            registry.getScheduler().runNow(player, () -> {
                var packetHiding = packetHiding();
                if (packetHiding != null) {
                    packetHiding.showAllPreviousHeads(player);
                }
                onJoin(player);
            });
        }
    }

    public void loadOnlinePlayers() {
        if (needsFoundHeads()) {
            Bukkit.getOnlinePlayers().forEach(this::loadFoundHeads);
        } else {
            Bukkit.getOnlinePlayers().forEach(this::refreshEntitiesOnItsThread);
        }
    }

    private void refreshEntitiesOnItsThread(Player player) {
        registry.getScheduler().runNow(player, () -> refreshEntities(player));
    }

    public void onHeadRemoved(HeadLocation head) {
        var hunt = registry.getHuntService().getHuntById(head.getHuntId());
        if (hunt == null || !hunt.hidesFoundHeads() || !refreshQueued.compareAndSet(false, true)) {
            return;
        }

        registry.getScheduler().runTask(() -> {
            refreshQueued.set(false);
            Bukkit.getOnlinePlayers().forEach(this::refreshEntitiesOnItsThread);
        });
    }

    public void onQuit(UUID playerUuid) {
        foundHeads.remove(playerUuid);
        revealedHeads.remove(playerUuid);

        var packetHiding = packetHiding();
        if (packetHiding != null) {
            packetHiding.invalidatePlayerCache(playerUuid);
        }
    }

    public void refreshEntities(Player player) {
        registry.getVisualService().forEachSpawned((head, entities) ->
                setVisible(player, head, entities, isVisible(player.getUniqueId(), head)));
    }

    public boolean isVisible(UUID playerUuid, HeadLocation head) {
        if (hidesFound(head) && hasFound(playerUuid, head.getUuid())) {
            return false;
        }

        var hunt = registry.getHuntService().getHuntById(head.getHuntId());
        if (hunt == null) {
            return true;
        }

        if (hunt.getConfig().getRevealDistance() > 0 && !isRevealed(playerUuid, head.getUuid())) {
            return false;
        }

        return hunt.assigns(playerUuid, head.getUuid());
    }

    private boolean isRestricted(HeadLocation head) {
        if (hidesFound(head)) {
            return true;
        }
        var hunt = registry.getHuntService().getHuntById(head.getHuntId());
        return hunt != null && hunt.getConfig().getRevealDistance() > 0;
    }

    public boolean hidesFound(HeadLocation head) {
        var hunt = registry.getHuntService().getHuntById(head.getHuntId());
        return hunt != null ? hunt.hidesFoundHeads() : registry.getConfigService().isHideFoundHeads();
    }

    private boolean needsFoundHeads() {
        return registry.getConfigService().isHideFoundHeads()
                || registry.getHuntService().getAllHunts().stream().anyMatch(HBHunt::hidesFoundHeads);
    }

    public boolean isRevealed(UUID playerUuid, UUID headUuid) {
        var revealed = revealedHeads.get(playerUuid);
        return revealed != null && revealed.contains(headUuid);
    }

    private void loadFoundHeads(Player player) {
        registry.getStorageService().getHeadsPlayer(player.getUniqueId()).whenComplete(player, heads -> {
            if (heads == null || !player.isOnline()) {
                return;
            }

            Set<UUID> found = ConcurrentHashMap.newKeySet();
            found.addAll(heads);
            foundHeads.put(player.getUniqueId(), found);
            refreshEntities(player);
        });
    }

    private boolean hasFound(UUID playerUuid, UUID headUuid) {
        var found = foundHeads.get(playerUuid);
        return found != null && found.contains(headUuid);
    }

    private void setVisible(Player player, HeadLocation head, List<Entity> entities, boolean visible) {
        registry.getVisualService().setVisible(player, head, visible);
        for (var entity : entities) {
            if (visible) {
                player.showEntity(HeadBlocks.getInstance(), entity);
            } else {
                player.hideEntity(HeadBlocks.getInstance(), entity);
            }
        }
    }

    private HeadHidingPacketListener packetHiding() {
        var hook = HeadBlocks.getInstance().getPacketEventsHook();
        return hook != null && hook.isEnabled() ? hook.getHeadHidingListener() : null;
    }
}
