package fr.aerwyn81.headblocks.services;

import fr.aerwyn81.headblocks.ServiceRegistry;
import fr.aerwyn81.headblocks.api.events.HeadCreatedEvent;
import fr.aerwyn81.headblocks.data.head.visual.HeadContent;
import fr.aerwyn81.headblocks.data.hunt.HBHunt;
import fr.aerwyn81.headblocks.data.hunt.behavior.SpawnBehavior;
import fr.aerwyn81.headblocks.data.hunt.behavior.spawn.AreaOptions;
import fr.aerwyn81.headblocks.data.hunt.requirement.area.AreaProvider;
import fr.aerwyn81.headblocks.data.reward.Reward;
import fr.aerwyn81.headblocks.utils.internal.InternalException;
import fr.aerwyn81.headblocks.utils.internal.LogUtil;
import org.bukkit.Bukkit;
import org.bukkit.Location;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;
import java.util.function.Supplier;

public class AreaPlacementService {
    static final int COLUMNS_PER_HEAD = 10;
    static final int PARALLEL_COLUMNS = 4;

    private final ServiceRegistry registry;

    public AreaPlacementService(ServiceRegistry registry) {
        this.registry = registry;
    }

    public record HeadSpec(HeadContent content, String name, List<Reward> rewards) {
        public HeadSpec {
            rewards = List.copyOf(rewards);
        }

        public static HeadSpec of(HeadContent content) {
            return new HeadSpec(content, "", List.of());
        }
    }

    public void place(HBHunt hunt, HeadContent content, int count, AreaOptions options, IntConsumer onDone) {
        place(hunt, () -> HeadSpec.of(content), count, options, () -> isRegistered(hunt), onDone);
    }

    public void place(HBHunt hunt, Supplier<HeadSpec> specs, int count, AreaOptions options, BooleanSupplier alive,
                      IntConsumer onDone) {
        var job = new Job(hunt, SpawnBehavior.areaOf(hunt), specs, count, options, alive, onDone, new AtomicInteger(),
                new AtomicInteger(), new AtomicInteger(count * COLUMNS_PER_HEAD), new AtomicInteger(PARALLEL_COLUMNS));
        for (int chain = 0; chain < PARALLEL_COLUMNS; chain++) {
            next(job, true);
        }
    }

    public boolean isRegistered(HBHunt hunt) {
        return registry.getHuntService().getHuntById(hunt.getId()) != null;
    }

    private record Job(HBHunt hunt, AreaProvider area, Supplier<HeadSpec> specs, int count, AreaOptions options,
                       BooleanSupplier alive, IntConsumer onDone, AtomicInteger placed, AtomicInteger reserved,
                       AtomicInteger columnsLeft, AtomicInteger chains) {
    }

    private void next(Job job, boolean first) {
        var column = job.placed().get() >= job.count() || job.columnsLeft().getAndDecrement() <= 0
                || !job.alive().getAsBoolean() ? null : AreaOptions.randomColumn(job.area());
        if (column == null) {
            if (job.chains().decrementAndGet() == 0) {
                registry.getScheduler().runTask(() -> job.onDone().accept(job.placed().get()));
            }
            return;
        }

        Runnable step = () -> {
            try {
                if (job.alive().getAsBoolean()) {
                    placeIfRoomLeft(job, column);
                }
            } catch (RuntimeException e) {
                LogUtil.error("Error while placing a head of the hunt {0}: {1}", job.hunt().getId(), e.getMessage());
            }
            next(job, false);
        };

        if (first) {
            registry.getScheduler().runTask(column, step);
        } else {
            registry.getScheduler().runTaskLater(column, step, 1L);
        }
    }

    private void placeIfRoomLeft(Job job, Location column) {
        boolean placed = false;
        try {
            placed = job.reserved().incrementAndGet() <= job.count() && tryPlace(job, column);
        } finally {
            if (placed) {
                job.placed().incrementAndGet();
            } else {
                job.reserved().decrementAndGet();
            }
        }
    }

    private boolean isFree(Location candidate) {
        var headService = registry.getHeadService();
        return headService.getHeadAt(candidate) == null && headService.getHeadAt(candidate.clone().add(0, -1, 0)) == null;
    }

    private boolean tryPlace(Job job, Location column) {
        var world = column.getWorld();
        if (world == null) {
            return false;
        }

        world.getChunkAt(column.getBlockX() >> 4, column.getBlockZ() >> 4);
        var spot = job.options().pickInChunk(job.area(), column,
                this::isFree);
        if (spot == null) {
            return false;
        }

        var spec = job.specs().get();
        return spec != null && save(job.hunt(), spot.clone().add(0.5, 0, 0.5), AreaOptions.randomYaw(), spec);
    }

    public boolean save(HBHunt hunt, Location location, float yaw, HeadSpec spec) {
        try {
            var uuid = registry.getHeadService().saveHeadLocation(location, spec.content(), yaw, hunt.getId(), true);
            var head = registry.getHeadService().getHeadByUUID(uuid);
            if (head != null && registry.getVisualService().isBlockRendered(head) && !registry.getVisualService().placeBlock(head)) {
                registry.getHeadService().removeHeadLocation(head, true);
                return false;
            }

            if (head != null && (!spec.name().isEmpty() || !spec.rewards().isEmpty())) {
                head.setName(spec.name());
                spec.rewards().forEach(head::addReward);
                registry.getHeadService().saveHeadInConfig(head);
            }

            Bukkit.getPluginManager().callEvent(new HeadCreatedEvent(uuid, location, hunt.getId()));
            return true;
        } catch (InternalException ex) {
            LogUtil.error("Error while placing a head of the hunt {0}: {1}", hunt.getId(), ex.getMessage());
            return false;
        }
    }
}
