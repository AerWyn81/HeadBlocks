package fr.aerwyn81.headblocks.services.gui.types;

import fr.aerwyn81.headblocks.ServiceRegistry;
import fr.aerwyn81.headblocks.data.hunt.HBHunt;
import fr.aerwyn81.headblocks.data.hunt.HuntState;
import fr.aerwyn81.headblocks.data.hunt.behavior.*;
import fr.aerwyn81.headblocks.data.hunt.behavior.schedule.ScheduleMode;
import fr.aerwyn81.headblocks.services.*;
import fr.aerwyn81.headblocks.utils.scheduler.SchedulerAdapter;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class HuntBehaviorsGuiTest {

    @Mock
    private ServiceRegistry registry;
    @Mock
    private HuntService huntService;
    @Mock
    private HuntConfigService huntConfigService;
    @Mock
    private StorageService storageService;
    @Mock
    private SpawnService spawnService;
    @Mock
    private LanguageService languageService;
    @Mock
    private ConfigService configService;
    @Mock
    private GuiService guiService;
    @Mock
    private ScheduledConfigGui scheduledConfigGui;
    @Mock
    private ConfirmGui confirmGui;
    @Mock
    private OrderGui orderGui;
    @Mock
    private SchedulerAdapter scheduler;
    @Mock
    private HeadVisibilityService visibilityService;
    @Mock
    private Player player;

    private MockedStatic<Bukkit> bukkit;
    private HuntBehaviorsGui gui;
    private HBHunt hunt;

    @BeforeEach
    void setUp() {
        lenient().when(registry.getHuntService()).thenReturn(huntService);
        lenient().when(registry.getHuntConfigService()).thenReturn(huntConfigService);
        lenient().when(registry.getStorageService()).thenReturn(storageService);
        lenient().when(registry.getSpawnService()).thenReturn(spawnService);
        lenient().when(registry.getLanguageService()).thenReturn(languageService);
        lenient().when(registry.getGuiService()).thenReturn(guiService);
        lenient().when(registry.getScheduler()).thenReturn(scheduler);
        lenient().when(registry.getVisibilityService()).thenReturn(visibilityService);
        lenient().when(guiService.getScheduledConfigManager()).thenReturn(scheduledConfigGui);
        lenient().when(guiService.getConfirmGui()).thenReturn(confirmGui);
        lenient().when(guiService.getOrderManager()).thenReturn(orderGui);
        lenient().when(languageService.message(anyString())).thenReturn("msg");
        lenient().when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        lenient().doAnswer(invocation -> {
            ((Runnable) invocation.getArgument(0)).run();
            return null;
        }).when(scheduler).runTaskAsync(any(Runnable.class));

        bukkit = mockStatic(Bukkit.class);
        bukkit.when(Bukkit::getOnlinePlayers).thenReturn(List.of());

        hunt = new HBHunt(configService, "easter", "Easter", HuntState.ACTIVE, 1, "EGG");
        lenient().when(huntService.getHuntById("easter")).thenReturn(hunt);

        gui = spy(new HuntBehaviorsGui(registry));
        lenient().doNothing().when(gui).open(any(), anyString());
    }

    @AfterEach
    void tearDown() {
        bukkit.close();
    }

    private void withBehaviors(Behavior... behaviors) {
        var list = new ArrayList<Behavior>();
        list.add(new FreeBehavior());
        list.addAll(List.of(behaviors));
        hunt.setBehaviors(list);
    }

    private static Behavior behavior(Class<? extends Behavior> type, String id) {
        var behavior = mock(type);
        lenient().when(behavior.getId()).thenReturn(id);
        return behavior;
    }

    @Test
    void addingOrdered_savesTheHuntWithIt() {
        withBehaviors();

        gui.add(player, "easter", "ordered");

        assertThat(hunt.getBehaviors()).extracting(Behavior::getId).containsExactly("free", "ordered");
        verify(huntConfigService).saveHunt(hunt);
        verify(storageService).incrementHuntVersion();
        verify(languageService).message("Gui.HuntBehaviorsOrderHint");
        verify(orderGui).openOrderGuiForHunt(eq(player), eq(hunt), any());
    }

    @Test
    void addingOrdered_toASpawnHunt_isRefused() {
        withBehaviors(behavior(SpawnBehavior.class, SpawnBehavior.ID));

        gui.add(player, "easter", "ordered");

        verify(languageService).message("Gui.HuntBehaviorsExclusive");
        verifyNoInteractions(huntConfigService);
    }

    @Test
    @SuppressWarnings("unchecked")
    void addingSchedule_savesTheModeChosenInTheScheduleMenu() {
        withBehaviors();

        gui.add(player, "easter", "scheduled");

        var done = ArgumentCaptor.forClass(Consumer.class);
        verify(scheduledConfigGui).open(eq(player), done.capture(), any());
        var mode = mock(ScheduleMode.class);
        done.getValue().accept(mode);
        assertThat(hunt.getBehaviors()).filteredOn(ScheduledBehavior.class::isInstance)
                .singleElement().extracting(b -> ((ScheduledBehavior) b).getScheduleMode()).isEqualTo(mode);
    }

    @Test
    void removingSpawn_removesItsHeadsAndResetsTheProgress() throws Exception {
        withBehaviors(behavior(SpawnBehavior.class, SpawnBehavior.ID));

        gui.remove(player, "easter", SpawnBehavior.ID);

        assertThat(hunt.getBehaviors()).extracting(Behavior::getId).containsExactly("free");
        verify(spawnService).deleteHunt("easter");
        verify(visibilityService).refreshHiding();
        verify(storageService).deletePlayerProgressForHunt("easter");
        verify(huntConfigService).saveHunt(hunt);
        verify(languageService).message("Messages.HuntBehaviorRemoved");
    }

    @Test
    void removingOrdered_resetsTheProgress() throws Exception {
        withBehaviors(behavior(OrderedBehavior.class, "ordered"));

        gui.remove(player, "easter", "ordered");

        verify(storageService).deletePlayerProgressForHunt("easter");
        verify(spawnService, never()).deleteHunt(anyString());
    }

    @Test
    void removingSchedule_keepsTheProgress() throws Exception {
        withBehaviors(behavior(ScheduledBehavior.class, "scheduled"));

        gui.remove(player, "easter", "scheduled");

        assertThat(hunt.getBehaviors()).extracting(Behavior::getId).containsExactly("free");
        verify(storageService, never()).deletePlayerProgressForHunt(anyString());
        verify(languageService).message("Messages.HuntEditSaved");
    }

    @Test
    void removingFromADeletedHunt_isRefused() {
        when(huntService.getHuntById("gone")).thenReturn(null);

        gui.remove(player, "gone", "ordered");

        verify(languageService).message("Messages.HuntEditGone");
        verifyNoInteractions(huntConfigService);
    }

    @Test
    void put_replacesTheBehaviorWithTheSameId() {
        var old = behavior(ScheduledBehavior.class, "scheduled");
        withBehaviors(old);
        var updated = behavior(ScheduledBehavior.class, "scheduled");

        gui.put(player, "easter", updated);

        assertThat(hunt.getBehaviors()).containsExactly(hunt.getBehaviors().getFirst(), updated);
    }

    @Test
    void removingAPerPlayerSpawn_removesTheHeadsOfThePool() {
        var spawn = (SpawnBehavior) behavior(SpawnBehavior.class, SpawnBehavior.ID);
        when(spawn.perPlayer()).thenReturn(true);
        withBehaviors(spawn);
        var pool = mock(SpawnPool.class);
        when(spawnService.pool()).thenReturn(pool);

        gui.remove(player, "easter", SpawnBehavior.ID);

        verify(pool).clear(hunt);
        verify(spawnService).deleteHunt("easter");
    }

    @Test
    void removingOrdered_refreshesWhatOnlinePlayersSee() {
        withBehaviors(behavior(OrderedBehavior.class, "ordered"));
        var online = mock(Player.class);
        var uuid = UUID.randomUUID();
        when(online.getUniqueId()).thenReturn(uuid);
        bukkit.when(Bukkit::getOnlinePlayers).thenReturn(List.of(online));
        bukkit.when(() -> Bukkit.getPlayer(uuid)).thenReturn(online);
        doAnswer(invocation -> {
            ((Runnable) invocation.getArgument(1)).run();
            return null;
        }).when(scheduler).runNow(any(org.bukkit.entity.Entity.class), any(Runnable.class));

        gui.remove(player, "easter", "ordered");

        verify(storageService).invalidateCachePlayer(uuid);
        verify(visibilityService).onHuntReset(online, hunt);
    }

    @Test
    void addingSpawn_toAHuntThatHasHeads_isRefused() {
        withBehaviors();
        hunt.addHead(UUID.randomUUID());

        gui.add(player, "easter", SpawnBehavior.ID);

        verify(languageService).message("Gui.HuntBehaviorsSpawnNeedsNoHeads");
        verifyNoInteractions(huntConfigService);
        assertThat(hunt.getBehaviors()).extracting(Behavior::getId).containsExactly("free");
    }
}
