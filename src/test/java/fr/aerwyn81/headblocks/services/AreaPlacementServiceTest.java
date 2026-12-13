package fr.aerwyn81.headblocks.services;

import fr.aerwyn81.headblocks.ServiceRegistry;
import fr.aerwyn81.headblocks.data.HeadLocation;
import fr.aerwyn81.headblocks.data.head.visual.HeadContent;
import fr.aerwyn81.headblocks.data.hunt.HBHunt;
import fr.aerwyn81.headblocks.data.hunt.HuntState;
import fr.aerwyn81.headblocks.data.hunt.behavior.spawn.AreaOptions;
import fr.aerwyn81.headblocks.data.hunt.requirement.RequirementMode;
import fr.aerwyn81.headblocks.data.hunt.requirement.RequirementSet;
import fr.aerwyn81.headblocks.data.hunt.requirement.area.CuboidAreaProvider;
import fr.aerwyn81.headblocks.data.hunt.requirement.types.AreaRequirement;
import fr.aerwyn81.headblocks.utils.internal.InternalException;
import fr.aerwyn81.headblocks.utils.scheduler.SchedulerAdapter;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.plugin.PluginManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.IntFunction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AreaPlacementServiceTest {

    @Mock
    private ServiceRegistry registry;

    @Mock
    private ConfigService configService;

    @Mock
    private HeadService headService;

    @Mock
    private HeadVisualService visualService;

    @Mock
    private SchedulerAdapter scheduler;

    @Mock
    private HuntService huntService;

    @Mock
    private World world;

    private MockedStatic<Bukkit> bukkit;
    private HBHunt hunt;
    private IntFunction<Material> column = y -> y <= 63 ? Material.STONE : Material.AIR;
    private final Map<String, Block> blocks = new HashMap<>();
    private final Set<String> taken = new HashSet<>();
    private final HeadContent content = HeadContent.head("tex");

    @BeforeEach
    void setUp() throws InternalException {
        var pluginManager = mock(PluginManager.class);
        bukkit = mockStatic(Bukkit.class);
        bukkit.when(() -> Bukkit.getWorld("world")).thenReturn(world);
        bukkit.when(Bukkit::getPluginManager).thenReturn(pluginManager);
        lenient().when(world.getName()).thenReturn("world");
        lenient().when(world.getMinHeight()).thenReturn(-64);
        lenient().when(world.getMaxHeight()).thenReturn(320);
        lenient().when(world.getHighestBlockYAt(anyInt(), anyInt(), any(org.bukkit.HeightMap.class))).thenAnswer(invocation -> {
            for (int y = 319; y > -64; y--) {
                if (column.apply(y) != Material.AIR) {
                    return y;
                }
            }
            return -64;
        });
        lenient().when(world.getBlockAt(anyInt(), anyInt(), anyInt())).thenAnswer(invocation ->
                block(invocation.getArgument(0), invocation.getArgument(1), invocation.getArgument(2)));

        lenient().when(registry.getScheduler()).thenReturn(scheduler);
        lenient().when(registry.getHeadService()).thenReturn(headService);
        lenient().when(registry.getVisualService()).thenReturn(visualService);
        lenient().doAnswer(invocation -> {
            ((Runnable) invocation.getArgument(1)).run();
            return null;
        }).when(scheduler).runTask(any(Location.class), any(Runnable.class));
        lenient().doAnswer(invocation -> {
            ((Runnable) invocation.getArgument(0)).run();
            return null;
        }).when(scheduler).runTask(any(Runnable.class));
        lenient().doAnswer(invocation -> {
            ((Runnable) invocation.getArgument(1)).run();
            return null;
        }).when(scheduler).runTaskLater(any(Location.class), any(Runnable.class), anyLong());
        lenient().when(headService.getHeadAt(any())).thenAnswer(invocation -> {
            Location location = invocation.getArgument(0);
            return taken.contains(key(location)) ? mock(HeadLocation.class) : null;
        });
        lenient().when(headService.saveHeadLocation(any(Location.class), eq(content), anyFloat(), eq("event"), eq(true))).thenAnswer(invocation -> {
            taken.add(key(invocation.getArgument(0)));
            return UUID.randomUUID();
        });

        hunt = new HBHunt(configService, "event", "Event", HuntState.ACTIVE, 1, "D");
        lenient().when(registry.getHuntService()).thenReturn(huntService);
        lenient().when(huntService.getHuntById("event")).thenReturn(hunt);
        hunt.setRequirements(new RequirementSet(registry, RequirementMode.ALL,
                List.of(new AreaRequirement(registry, new CuboidAreaProvider("world", 0, 50, 0, 15, 80, 15), null, false, false, null))));
    }

    @AfterEach
    void tearDown() {
        bukkit.close();
    }

    private static String key(Location location) {
        return location.getBlockX() + ":" + location.getBlockY() + ":" + location.getBlockZ();
    }

    private Block block(int x, int y, int z) {
        return blocks.computeIfAbsent(x + ":" + y + ":" + z, k -> {
            var type = column.apply(y);
            var block = mock(Block.class);
            lenient().when(block.getType()).thenReturn(type);
            lenient().when(block.isEmpty()).thenReturn(type == Material.AIR);
            lenient().when(block.getLocation()).thenReturn(new Location(world, x, y, z));
            lenient().when(block.getRelative(0, -1, 0)).thenAnswer(invocation -> block(x, y - 1, z));
            return block;
        });
    }

    private int place(int count, AreaOptions options) {
        var result = new AtomicInteger(-1);
        new AreaPlacementService(registry).place(hunt, content, count, options, result::set);
        return result.get();
    }

    @Test
    void placesTheRequestedHeadsOnTheGroundOfTheArea() throws InternalException {
        assertThat(place(5, AreaOptions.DEFAULT)).isEqualTo(5);

        verify(headService, times(5)).saveHeadLocation(argThat(location ->
                        location.getY() == 64 && location.getX() % 1 == 0.5 && location.getX() < 16 && location.getZ() < 16),
                eq(content), anyFloat(), eq("event"), eq(true));
        verify(world, atLeastOnce()).getChunkAt(anyInt(), anyInt());
    }

    @Test
    void neverPlacesTwoHeadsOnTheSameSpot() {
        column = y -> y <= 63 ? Material.STONE : Material.AIR;

        assertThat(place(20, AreaOptions.DEFAULT)).isEqualTo(20);
        assertThat(taken).hasSize(20);
    }

    @Test
    void forbiddenGround_placesNothing() throws InternalException {
        assertThat(place(3, AreaOptions.fromArguments(List.of("on:SAND")))).isZero();

        verify(headService, never()).saveHeadLocation(any(Location.class), any(HeadContent.class), anyFloat(), anyString(), anyBoolean());
    }

    @Test
    void blockRenderThatCannotBePlaced_isRemovedAgain() throws InternalException {
        var head = mock(HeadLocation.class);
        when(headService.getHeadByUUID(any())).thenReturn(head);
        when(visualService.isBlockRendered(head)).thenReturn(true);
        when(visualService.placeBlock(head)).thenReturn(false);

        assertThat(place(1, AreaOptions.DEFAULT)).isZero();

        verify(headService, atLeastOnce()).removeHeadLocation(head, true);
    }

    @Test
    void neverPlacesAHeadOnTopOfAnotherHead() throws InternalException {
        for (int x = 0; x <= 15; x++) {
            for (int z = 0; z <= 15; z++) {
                taken.add(x + ":64:" + z);
            }
        }
        column = y -> y <= 64 ? Material.STONE : Material.AIR;

        assertThat(place(3, AreaOptions.DEFAULT)).isZero();
        verify(headService, never()).saveHeadLocation(any(Location.class), any(HeadContent.class), anyFloat(), anyString(), anyBoolean());
    }

    @Test
    void unexpectedError_stillEndsThePlacement() throws InternalException {
        when(headService.saveHeadLocation(any(Location.class), any(HeadContent.class), anyFloat(), anyString(), anyBoolean()))
                .thenThrow(new IllegalStateException("boom"));

        assertThat(place(3, AreaOptions.DEFAULT)).isZero();
    }

    @Test
    void deletedHunt_stopsThePlacement() throws InternalException {
        when(huntService.getHuntById("event")).thenReturn(null);

        assertThat(place(3, AreaOptions.DEFAULT)).isZero();

        verify(headService, never()).saveHeadLocation(any(Location.class), any(HeadContent.class), anyFloat(), anyString(), anyBoolean());
    }

    @Test
    void huntReloadedFromAnotherServer_isStillPlacedIn() {
        when(huntService.getHuntById("event")).thenReturn(new HBHunt(configService, "event", "Event", HuntState.ACTIVE, 1, "D"));

        assertThat(new AreaPlacementService(registry).isRegistered(hunt)).isTrue();
    }

    @Test
    void cancelledMidway_stopsAndReportsWhatWasPlaced() {
        var result = new AtomicInteger(-1);

        new AreaPlacementService(registry).place(hunt, () -> AreaPlacementService.HeadSpec.of(content), 5, AreaOptions.DEFAULT,
                () -> taken.size() < 2, result::set);

        assertThat(result.get()).isEqualTo(2);
        assertThat(taken).hasSize(2);
    }

    @Test
    void templateNameAndRewards_areGivenToTheHead() {
        var head = mock(HeadLocation.class);
        when(headService.getHeadByUUID(any())).thenReturn(head);
        var reward = new fr.aerwyn81.headblocks.data.reward.Reward(fr.aerwyn81.headblocks.data.reward.RewardType.COMMAND, "give %player% cookie");
        var result = new AtomicInteger(-1);

        new AreaPlacementService(registry).place(hunt, () -> new AreaPlacementService.HeadSpec(content, "Snow gift", List.of(reward)),
                1, AreaOptions.DEFAULT, () -> true, result::set);

        assertThat(result.get()).isEqualTo(1);
        verify(head).setName("Snow gift");
        verify(head).addReward(reward);
        verify(headService).saveHeadInConfig(head);
    }

    @Test
    void columnInAnUnloadedWorld_placesNothing() {
        bukkit.when(() -> Bukkit.getWorld("world")).thenReturn(null);

        assertThat(place(2, AreaOptions.DEFAULT)).isZero();
    }

    @Test
    void placement_isSpreadOverTheTicks() {
        var nextTick = new java.util.ArrayDeque<Runnable>();
        doAnswer(invocation -> {
            nextTick.add(invocation.getArgument(1));
            return null;
        }).when(scheduler).runTaskLater(any(Location.class), any(Runnable.class), anyLong());
        var result = new AtomicInteger(-1);

        new AreaPlacementService(registry).place(hunt, content, 20, AreaOptions.DEFAULT, result::set);

        assertThat(taken).hasSizeLessThanOrEqualTo(AreaPlacementService.PARALLEL_COLUMNS);
        assertThat(result.get()).isEqualTo(-1);

        int ticks = 0;
        while (!nextTick.isEmpty()) {
            var tick = new java.util.ArrayList<>(nextTick);
            nextTick.clear();
            int before = taken.size();
            tick.forEach(Runnable::run);
            assertThat(taken.size() - before).isLessThanOrEqualTo(AreaPlacementService.PARALLEL_COLUMNS);
            ticks++;
        }

        assertThat(ticks).isGreaterThan(1);
        assertThat(result.get()).isEqualTo(20);
        assertThat(taken).hasSize(20);
    }
}
