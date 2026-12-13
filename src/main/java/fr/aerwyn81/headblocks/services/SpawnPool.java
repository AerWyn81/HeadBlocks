package fr.aerwyn81.headblocks.services;

import fr.aerwyn81.headblocks.ServiceRegistry;
import fr.aerwyn81.headblocks.data.head.visual.RenderMode;
import fr.aerwyn81.headblocks.data.hunt.HBHunt;
import fr.aerwyn81.headblocks.data.hunt.behavior.SpawnBehavior;
import fr.aerwyn81.headblocks.data.hunt.behavior.spawn.SpawnPoint;
import fr.aerwyn81.headblocks.services.AreaPlacementService.HeadSpec;
import fr.aerwyn81.headblocks.utils.internal.InternalException;
import fr.aerwyn81.headblocks.utils.internal.LogUtil;
import org.bukkit.Location;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;

public class SpawnPool {
    private final ServiceRegistry registry;
    private final AreaPlacementService placement;
    private final Map<String, Integer> generations = new ConcurrentHashMap<>();
    private final Map<String, Integer> filling = new ConcurrentHashMap<>();

    public SpawnPool(ServiceRegistry registry) {
        this(registry, new AreaPlacementService(registry));
    }

    SpawnPool(ServiceRegistry registry, AreaPlacementService placement) {
        this.registry = registry;
        this.placement = placement;
    }

    public static SpawnBehavior pooledOf(HBHunt hunt) {
        if (hunt == null) {
            return null;
        }
        for (var behavior : hunt.getBehaviors()) {
            if (behavior instanceof SpawnBehavior spawn && spawn.perPlayer()) {
                return spawn;
            }
        }
        return null;
    }

    public void ensure(HBHunt hunt) {
        var behavior = pooledOf(hunt);
        if (behavior != null && hunt.isActive() && hunt.getHeadCount() < behavior.poolSize()) {
            fill(hunt, behavior, behavior.poolSize() - hunt.getHeadCount(), null);
        }
    }

    public void add(HBHunt hunt, int count, IntConsumer onDone) {
        var behavior = pooledOf(hunt);
        if (behavior == null) {
            onDone.accept(0);
            return;
        }
        fill(hunt, behavior, count, onDone);
    }

    public void reroll(HBHunt hunt, IntConsumer onDone) {
        var behavior = pooledOf(hunt);
        if (behavior == null) {
            onDone.accept(0);
            return;
        }
        clear(hunt);
        fill(hunt, behavior, behavior.poolSize(), onDone);
    }

    public void cancel(String huntId) {
        generations.merge(huntId, 1, Integer::sum);
    }

    public void cancelAll() {
        List.copyOf(filling.keySet()).forEach(this::cancel);
    }

    public void clear(HBHunt hunt) {
        cancel(hunt.getId());
        for (var head : new ArrayList<>(registry.getHeadService().getHeadLocationsForHunt(hunt))) {
            try {
                registry.getHeadService().removeHeadLocation(head, true);
            } catch (InternalException e) {
                LogUtil.error("Cannot remove the head {0} of hunt {1}: {2}", head.getUuid(), hunt.getId(), e.getMessage());
            }
        }
    }

    public void dropOffPoints(HBHunt hunt) {
        var behavior = pooledOf(hunt);
        if (behavior == null || behavior.placement() != SpawnBehavior.Placement.POINTS) {
            return;
        }

        for (var head : new ArrayList<>(registry.getHeadService().getHeadLocationsForHunt(hunt))) {
            var location = head.getLocation();
            if (location == null || location.getWorld() == null
                    || behavior.points().stream().anyMatch(point -> point.matches(location))) {
                continue;
            }
            try {
                registry.getHeadService().removeHeadLocation(head, true);
            } catch (InternalException e) {
                LogUtil.error("Cannot remove the head {0} of hunt {1}: {2}", head.getUuid(), hunt.getId(), e.getMessage());
            }
        }
    }

    public boolean isFilling(HBHunt hunt) {
        return filling.containsKey(hunt.getId());
    }

    private void fill(HBHunt hunt, SpawnBehavior behavior, int count, IntConsumer onDone) {
        int generation = generations.getOrDefault(hunt.getId(), 0);
        if (count <= 0 || Objects.equals(filling.put(hunt.getId(), generation), generation)) {
            done(onDone, 0);
            return;
        }

        BooleanSupplier alive = () -> generations.getOrDefault(hunt.getId(), 0) == generation
                && registry.getHuntService().getHuntById(hunt.getId()) != null;
        renderAsEntities(hunt);
        IntConsumer finish = placed -> {
            filling.remove(hunt.getId(), generation);
            registry.getStorageService().incrementHuntVersion();
            registry.getVisibilityService().loadOnlinePlayers();
            var current = registry.getHuntService().getHuntById(hunt.getId());
            if (alive.getAsBoolean() && current != null && current.getHeadCount() < behavior.goal()) {
                LogUtil.warning("Hunt {0}: only {1} head(s) could be placed for a goal of {2} per player.",
                        hunt.getId(), current.getHeadCount(), behavior.goal());
            }
            done(onDone, placed);
        };

        if (behavior.placement() == SpawnBehavior.Placement.AREA) {
            placement.place(hunt, () -> specOf(behavior), count, behavior.area(), alive, finish);
        } else {
            placeOnPoints(hunt, behavior, count, alive, finish);
        }
    }

    private void placeOnPoints(HBHunt hunt, SpawnBehavior behavior, int count, BooleanSupplier alive, IntConsumer finish) {
        List<SpawnPoint> free = behavior.points().stream()
                .filter(point -> point.toLocation() != null)
                .filter(point -> registry.getHeadService().getHeadAt(point.toLocation()) == null)
                .limit(count)
                .toList();
        if (free.isEmpty()) {
            registry.getScheduler().runTask(() -> finish.accept(0));
            return;
        }

        var placed = new AtomicInteger();
        var left = new AtomicInteger(free.size());
        for (SpawnPoint point : free) {
            var location = point.toLocation();
            var center = new Location(location.getWorld(), location.getBlockX() + 0.5, location.getBlockY(), location.getBlockZ() + 0.5);
            registry.getScheduler().runTask(center, () -> {
                try {
                    var spec = alive.getAsBoolean() ? specOf(behavior) : null;
                    if (spec != null && placement.save(hunt, center, point.yaw(), spec)) {
                        placed.incrementAndGet();
                    }
                } catch (RuntimeException e) {
                    LogUtil.error("Error while placing a head of the hunt {0}: {1}", hunt.getId(), e.getMessage());
                }
                if (left.decrementAndGet() == 0) {
                    registry.getScheduler().runTask(() -> finish.accept(placed.get()));
                }
            });
        }
    }

    private HeadSpec specOf(SpawnBehavior behavior) {
        var template = behavior.pickTemplate();
        return template == null ? null : new HeadSpec(template.content(), template.name(), template.drawRewards());
    }

    private void renderAsEntities(HBHunt hunt) {
        if (hunt.getConfig().getRenderMode() != RenderMode.BLOCK) {
            return;
        }
        hunt.getConfig().setRenderMode(RenderMode.DISPLAY);
        registry.getHuntConfigService().saveHunt(hunt);
        LogUtil.info("Hunt {0}: heads per player are rendered as entities so each player only sees their own.", hunt.getId());
    }

    private static void done(IntConsumer onDone, int placed) {
        if (onDone != null) {
            onDone.accept(placed);
        }
    }
}
