package fr.aerwyn81.headblocks.services;

import fr.aerwyn81.headblocks.ServiceRegistry;
import fr.aerwyn81.headblocks.data.HeadLocation;
import fr.aerwyn81.headblocks.data.head.visual.HeadContent;
import fr.aerwyn81.headblocks.data.head.visual.RenderMode;
import fr.aerwyn81.headblocks.data.hunt.HBHunt;
import fr.aerwyn81.headblocks.data.hunt.HuntState;
import fr.aerwyn81.headblocks.data.hunt.behavior.SpawnBehavior;
import fr.aerwyn81.headblocks.data.hunt.behavior.SpawnBehaviors;
import fr.aerwyn81.headblocks.data.hunt.behavior.spawn.SpawnPoint;
import fr.aerwyn81.headblocks.data.hunt.behavior.spawn.SpawnTemplate;
import fr.aerwyn81.headblocks.services.AreaPlacementService.HeadSpec;
import fr.aerwyn81.headblocks.utils.scheduler.SchedulerAdapter;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.IntConsumer;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SpawnPoolTest {

    @Mock
    private ServiceRegistry registry;

    @Mock
    private ConfigService configService;

    @Mock
    private HeadService headService;

    @Mock
    private StorageService storageService;

    @Mock
    private HuntConfigService huntConfigService;

    @Mock
    private HeadVisibilityService visibilityService;

    @Mock
    private SchedulerAdapter scheduler;

    @Mock
    private AreaPlacementService placement;

    @Mock
    private HuntService huntService;

    @Mock
    private World world;

    private MockedStatic<Bukkit> bukkit;
    private SpawnPool pool;
    private HBHunt hunt;
    private final SpawnTemplate gift = new SpawnTemplate("gift", "Gift", 1, HeadContent.head("tex"), List.of());

    @BeforeEach
    void setUp() {
        lenient().when(registry.getHeadService()).thenReturn(headService);
        lenient().when(registry.getStorageService()).thenReturn(storageService);
        lenient().when(registry.getHuntConfigService()).thenReturn(huntConfigService);
        lenient().when(registry.getVisibilityService()).thenReturn(visibilityService);
        lenient().when(registry.getScheduler()).thenReturn(scheduler);
        lenient().doAnswer(invocation -> {
            ((Runnable) invocation.getArgument(0)).run();
            return null;
        }).when(scheduler).runTask(any(Runnable.class));
        lenient().doAnswer(invocation -> {
            ((Runnable) invocation.getArgument(1)).run();
            return null;
        }).when(scheduler).runTask(any(Location.class), any(Runnable.class));

        bukkit = mockStatic(Bukkit.class);
        bukkit.when(() -> Bukkit.getWorld("world")).thenReturn(world);

        pool = new SpawnPool(registry, placement);
        hunt = new HBHunt(configService, "event", "Event", HuntState.ACTIVE, 1, "D");
        lenient().when(registry.getHuntService()).thenReturn(huntService);
        lenient().when(huntService.getHuntById("event")).thenReturn(hunt);
    }

    @AfterEach
    void tearDown() {
        bukkit.close();
    }

    private void areaPool(int goal, int poolSize) {
        hunt.setBehaviors(List.of(SpawnBehaviors.perPlayer(registry, SpawnBehavior.Placement.AREA, List.of(), goal, poolSize, List.of(gift))));
    }

    @SuppressWarnings("unchecked")
    private Supplier<HeadSpec> placedSpecs(int count) {
        var specs = ArgumentCaptor.forClass(Supplier.class);
        verify(placement).place(eq(hunt), specs.capture(), eq(count), any(), any(), any());
        return specs.getValue();
    }

    @Test
    void ensure_fillsAnEmptyActiveHuntWithItsPool() {
        areaPool(10, 0);

        pool.ensure(hunt);

        var spec = placedSpecs(30).get();
        assertThat(spec.content()).isEqualTo(gift.content());
        assertThat(spec.name()).isEqualTo("Gift");
    }

    @Test
    void ensure_keepsAFullPool() {
        areaPool(1, 0);
        for (int i = 0; i < 3; i++) {
            hunt.addHead(UUID.randomUUID());
        }

        pool.ensure(hunt);

        verifyNoInteractions(placement);
    }

    @Test
    void ensure_completesAPoolCutShort() {
        areaPool(10, 0);
        for (int i = 0; i < 12; i++) {
            hunt.addHead(UUID.randomUUID());
        }

        pool.ensure(hunt);

        verify(placement).place(eq(hunt), any(Supplier.class), eq(18), any(), any(), any());
    }

    @Test
    void ensure_inactiveOrSharedHunt_placesNothing() {
        areaPool(10, 0);
        hunt.setState(HuntState.INACTIVE);
        pool.ensure(hunt);

        var shared = new HBHunt(configService, "race", "Race", HuntState.ACTIVE, 1, "D");
        shared.setBehaviors(List.of(SpawnBehaviors.area(registry)));
        pool.ensure(shared);

        verifyNoInteractions(placement);
        assertThat(SpawnPool.pooledOf(shared)).isNull();
    }

    @Test
    void fill_blockRenderedHunt_switchesToEntities() {
        when(configService.renderingMode()).thenReturn(RenderMode.BLOCK);
        areaPool(1, 0);

        pool.ensure(hunt);

        assertThat(hunt.getConfig().getRenderMode()).isEqualTo(RenderMode.DISPLAY);
        verify(huntConfigService).saveHunt(hunt);
    }

    @Test
    void fill_alreadyRunning_doesNotStartASecondOne() {
        areaPool(2, 0);

        pool.ensure(hunt);
        pool.ensure(hunt);

        verify(placement, times(1)).place(any(), any(Supplier.class), anyInt(), any(), any(), any());
        assertThat(pool.isFilling(hunt)).isTrue();
    }

    @Test
    void fill_done_refreshesThePlayersAndFreesTheHunt() {
        areaPool(2, 0);
        doAnswer(invocation -> {
            ((IntConsumer) invocation.getArgument(5)).accept(6);
            return null;
        }).when(placement).place(any(), any(Supplier.class), anyInt(), any(), any(), any());
        var placed = new AtomicInteger(-1);

        pool.add(hunt, 6, placed::set);

        assertThat(placed.get()).isEqualTo(6);
        assertThat(pool.isFilling(hunt)).isFalse();
        verify(storageService).incrementHuntVersion();
        verify(visibilityService).loadOnlinePlayers();
    }

    @Test
    void points_placesOneHeadOnEachFreePoint() {
        var points = List.of(new SpawnPoint("world", 0, 64, 0, 90f), new SpawnPoint("world", 4, 64, 0, 0f),
                new SpawnPoint("world", 8, 64, 0, 0f));
        hunt.setBehaviors(List.of(SpawnBehaviors.perPlayer(registry, SpawnBehavior.Placement.POINTS, points, 1, 0, List.of(gift))));
        when(headService.getHeadAt(any())).thenAnswer(invocation -> ((Location) invocation.getArgument(0)).getBlockX() == 4 ? mock(HeadLocation.class) : null);
        when(placement.save(eq(hunt), any(Location.class), anyFloat(), any())).thenReturn(true);
        var placed = new AtomicInteger(-1);

        pool.add(hunt, 3, placed::set);

        assertThat(placed.get()).isEqualTo(2);
        verify(placement).save(eq(hunt), argThat(location -> location.getX() == 0.5 && location.getZ() == 0.5), eq(90f), any());
        verify(placement, never()).save(eq(hunt), argThat(location -> location.getBlockX() == 4), anyFloat(), any());
    }

    @Test
    void dropOffPoints_removesOnlyTheHeadsLeftOnARemovedPoint() throws Exception {
        var points = List.of(new SpawnPoint("world", 0, 64, 0, 0f));
        hunt.setBehaviors(List.of(SpawnBehaviors.perPlayer(registry, SpawnBehavior.Placement.POINTS, points, 1, 0, List.of(gift))));
        var world = mock(org.bukkit.World.class);
        when(world.getName()).thenReturn("world");
        var kept = mock(HeadLocation.class);
        when(kept.getLocation()).thenReturn(new Location(world, 0.5, 64, 0.5));
        var stale = mock(HeadLocation.class);
        when(stale.getLocation()).thenReturn(new Location(world, 7.5, 64, 0.5));
        when(headService.getHeadLocationsForHunt(hunt)).thenReturn(List.of(kept, stale));

        pool.dropOffPoints(hunt);

        verify(headService).removeHeadLocation(stale, true);
        verify(headService, never()).removeHeadLocation(eq(kept), anyBoolean());
    }

    @Test
    void reroll_removesThePoolThenPlacesANewOne() throws Exception {
        areaPool(1, 5);
        var old = mock(HeadLocation.class);
        when(headService.getHeadLocationsForHunt(hunt)).thenReturn(List.of(old));

        pool.reroll(hunt, placed -> {
        });

        verify(headService).removeHeadLocation(old, true);
        placedSpecs(5);
    }

    private java.util.function.BooleanSupplier aliveOfFill(int times) {
        var alive = ArgumentCaptor.forClass(java.util.function.BooleanSupplier.class);
        verify(placement, times(times)).place(eq(hunt), any(Supplier.class), anyInt(), any(), alive.capture(), any());
        return alive.getAllValues().get(0);
    }

    @Test
    void clear_stopsTheFillInProgress() {
        areaPool(2, 0);
        pool.ensure(hunt);
        var alive = aliveOfFill(1);
        assertThat(alive.getAsBoolean()).isTrue();

        pool.clear(hunt);

        assertThat(alive.getAsBoolean()).isFalse();
    }

    @Test
    void reroll_whileFilling_startsANewFill() {
        areaPool(2, 0);
        pool.ensure(hunt);

        pool.reroll(hunt, placed -> {
        });

        assertThat(aliveOfFill(2).getAsBoolean()).isFalse();
        assertThat(pool.isFilling(hunt)).isTrue();
    }

    @Test
    void cancel_ofADeletedHunt_stopsItsFill() {
        areaPool(2, 0);
        pool.ensure(hunt);

        pool.cancel("event");

        assertThat(aliveOfFill(1).getAsBoolean()).isFalse();
    }

    @Test
    void cancelAll_stopsEveryFill_andLetsTheNextOneStart() {
        areaPool(2, 0);
        pool.ensure(hunt);

        pool.cancelAll();
        pool.ensure(hunt);

        assertThat(aliveOfFill(2).getAsBoolean()).isFalse();
    }

    @Test
    void fill_ofAHuntNoLongerRegistered_stops() {
        areaPool(2, 0);

        pool.ensure(hunt);
        when(huntService.getHuntById("event")).thenReturn(null);

        assertThat(aliveOfFill(1).getAsBoolean()).isFalse();
    }

    @Test
    void fill_ofAHuntReloadedFromAnotherServer_goesOn() {
        areaPool(2, 0);

        pool.ensure(hunt);
        when(huntService.getHuntById("event")).thenReturn(new HBHunt(configService, "event", "Event", HuntState.ACTIVE, 1, "D"));

        assertThat(aliveOfFill(1).getAsBoolean()).isTrue();
    }

    @Test
    void cancelledFill_finishing_doesNotFreeTheNewOne() {
        areaPool(2, 0);
        pool.ensure(hunt);
        var finishes = ArgumentCaptor.forClass(IntConsumer.class);
        pool.reroll(hunt, placed -> {
        });
        verify(placement, times(2)).place(eq(hunt), any(Supplier.class), anyInt(), any(), any(), finishes.capture());

        finishes.getAllValues().get(0).accept(1);

        assertThat(pool.isFilling(hunt)).isTrue();
    }
}
