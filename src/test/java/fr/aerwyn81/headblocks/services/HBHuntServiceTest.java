package fr.aerwyn81.headblocks.services;

import fr.aerwyn81.headblocks.api.events.HuntStateChangeEvent;
import fr.aerwyn81.headblocks.data.HeadLocation;
import fr.aerwyn81.headblocks.data.hunt.HBHunt;
import fr.aerwyn81.headblocks.data.hunt.HuntState;
import fr.aerwyn81.headblocks.utils.internal.InternalException;
import org.bukkit.Bukkit;
import org.bukkit.plugin.PluginManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class HBHuntServiceTest {

    @Mock
    private ConfigService configService;

    @Mock
    private HuntConfigService huntConfigService;

    @Mock
    private StorageService storageService;

    private HuntService huntService;

    @BeforeEach
    void setUp() throws Exception {
        // Return empty lists so doInitialize() doesn't fail
        when(huntConfigService.loadHunts()).thenReturn(new ArrayList<>());
        when(storageService.getHuntsFromDb()).thenReturn(new ArrayList<>());
        when(storageService.getHuntVersion()).thenReturn(0L);

        huntService = new HuntService(configService, huntConfigService, storageService);
    }

    // --- Registry ---

    @Test
    void registerHunt_addsToRegistry() {
        HBHunt hunt = new HBHunt(configService, "hunt1", "Test Hunt", HuntState.ACTIVE, 1, "D");

        huntService.registerHunt(hunt);

        assertThat(huntService.getHuntById("hunt1")).isSameAs(hunt);
        assertThat(huntService.huntExists("hunt1")).isTrue();
        assertThat(huntService.getHuntCount()).isGreaterThanOrEqualTo(2); // default + hunt1
    }

    @Test
    void registerHunt_replacesExistingWithSameId() {
        HBHunt hunt1 = new HBHunt(configService, "hunt1", "Original", HuntState.ACTIVE, 1, "D");
        HBHunt hunt2 = new HBHunt(configService, "hunt1", "Replaced", HuntState.ACTIVE, 2, "D");

        huntService.registerHunt(hunt1);
        huntService.registerHunt(hunt2);

        assertThat(huntService.getHuntById("hunt1").getDisplayName()).isEqualTo("Replaced");
    }

    @Test
    void unregisterHunt_removesFromRegistry() {
        HBHunt hunt = new HBHunt(configService, "hunt1", "Test", HuntState.ACTIVE, 1, "D");
        huntService.registerHunt(hunt);

        huntService.unregisterHunt("hunt1");

        assertThat(huntService.huntExists("hunt1")).isFalse();
    }

    @Test
    void unregisterHunt_nonExistent_noError() {
        assertThatNoException().isThrownBy(() -> huntService.unregisterHunt("nonexistent"));
    }

    @Test
    void getHuntById_unknown_returnsNull() {
        assertThat(huntService.getHuntById("nonexistent")).isNull();
    }

    @Test
    void getDefaultHunt_returnsHuntWithIdDefault() {
        // The default hunt is auto-created by doInitialize()
        assertThat(huntService.getDefaultHunt()).isNotNull();
        assertThat(huntService.getDefaultHunt().getId()).isEqualTo("default");
    }

    @Test
    void getDefaultHunt_isAlwaysPresent() {
        // Default hunt is created during initialization
        assertThat(huntService.getDefaultHunt()).isNotNull();
    }

    // --- Active hunts ---

    @Test
    void getActiveHunts_filtersInactive() {
        HBHunt active = new HBHunt(configService, "a", "Active", HuntState.ACTIVE, 1, "D");
        HBHunt inactive = new HBHunt(configService, "b", "Inactive", HuntState.INACTIVE, 2, "D");
        HBHunt archived = new HBHunt(configService, "c", "Archived", HuntState.ARCHIVED, 3, "D");

        huntService.registerHunt(active);
        huntService.registerHunt(inactive);
        huntService.registerHunt(archived);

        List<HBHunt> activeHunts = huntService.getActiveHunts();
        assertThat(activeHunts).contains(active)
                .doesNotContain(inactive, archived);
    }

    @Test
    void getAllHunts_returnsUnmodifiableCollection() {
        HBHunt hunt = new HBHunt(configService, "h1", "Test", HuntState.ACTIVE, 1, "D");
        huntService.registerHunt(hunt);

        Collection<HBHunt> all = huntService.getAllHunts();
        assertThat(all).hasSizeGreaterThanOrEqualTo(1);
        var otherHunt = new HBHunt(configService, "h2", "X", HuntState.ACTIVE, 1, "D");
        assertThatThrownBy(() -> all.add(otherHunt))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void isMultiHunt_singleHunt_false() {
        // Only the default hunt exists
        assertThat(huntService.getHuntCount()).isEqualTo(1);
        assertThat(huntService.isMultiHunt()).isFalse();
    }

    @Test
    void isMultiHunt_twoHunts_true() {
        huntService.registerHunt(new HBHunt(configService, "h2", "T", HuntState.ACTIVE, 1, "D"));
        assertThat(huntService.isMultiHunt()).isTrue();
    }

    @Test
    void getHuntNames_returnsAllIds() {
        huntService.registerHunt(new HBHunt(configService, "alpha", "A", HuntState.ACTIVE, 1, "D"));
        huntService.registerHunt(new HBHunt(configService, "beta", "B", HuntState.INACTIVE, 2, "D"));

        assertThat(huntService.getHuntNames()).contains("alpha", "beta", "default");
    }

    // --- Selected hunt session ---

    @Test
    void selectedHunt_defaultIsDefault() {
        UUID player = UUID.randomUUID();
        assertThat(huntService.getSelectedHunt(player)).isEqualTo("default");
    }

    @Test
    void setSelectedHunt_returnsSetValue() {
        UUID player = UUID.randomUUID();
        huntService.registerHunt(new HBHunt(configService, "custom", "Custom", HuntState.ACTIVE, 1, "D"));

        huntService.setSelectedHunt(player, "custom");

        assertThat(huntService.getSelectedHunt(player)).isEqualTo("custom");
    }

    @Test
    void clearSelectedHunt_revertsToDefault() {
        UUID player = UUID.randomUUID();
        huntService.setSelectedHunt(player, "custom");
        huntService.clearSelectedHunt(player);
        assertThat(huntService.getSelectedHunt(player)).isEqualTo("default");
    }

    @Test
    void forgetPlayer_clearsTheSelectionAndTheBehaviorsState() {
        UUID player = UUID.randomUUID();
        var behavior = mock(fr.aerwyn81.headblocks.data.hunt.behavior.Behavior.class);
        var hunt = new HBHunt(configService, "custom", "Custom", HuntState.ACTIVE, 1, "D");
        hunt.setBehaviors(List.of(behavior));
        huntService.registerHunt(hunt);
        huntService.setSelectedHunt(player, "custom");

        huntService.forgetPlayer(player);

        assertThat(huntService.getSelectedHunt(player)).isEqualTo("default");
        verify(behavior).forget(player);
    }

    @Test
    void unregisterHunt_revertsSelectionOfEveryPlayerOnIt() {
        UUID onDeleted = UUID.randomUUID();
        UUID onKept = UUID.randomUUID();
        huntService.registerHunt(new HBHunt(configService, "doomed", "Doomed", HuntState.ACTIVE, 1, "D"));
        huntService.registerHunt(new HBHunt(configService, "kept", "Kept", HuntState.ACTIVE, 2, "D"));
        huntService.setSelectedHunt(onDeleted, "doomed");
        huntService.setSelectedHunt(onKept, "kept");

        huntService.unregisterHunt("doomed");

        assertThat(huntService.getSelectedHunt(onDeleted)).isEqualTo("default");
        assertThat(huntService.getSelectedHunt(onKept)).isEqualTo("kept");
    }

    @Test
    void initialize_keepsTheSelectionOfAHuntThatStillExists() {
        UUID onKept = UUID.randomUUID();
        UUID onRemoved = UUID.randomUUID();
        huntService.registerHunt(new HBHunt(configService, "kept", "Kept", HuntState.ACTIVE, 1, "D"));
        huntService.registerHunt(new HBHunt(configService, "removed", "Removed", HuntState.ACTIVE, 1, "D"));
        huntService.setSelectedHunt(onKept, "kept");
        huntService.setSelectedHunt(onRemoved, "removed");
        when(huntConfigService.loadHunts()).thenReturn(new ArrayList<>(List.of(
                new HBHunt(configService, "kept", "Kept", HuntState.ACTIVE, 1, "D"))));

        huntService.initialize();

        assertThat(huntService.getSelectedHunt(onKept)).isEqualTo("kept");
        assertThat(huntService.getSelectedHunt(onRemoved)).isEqualTo("default");
        huntService.registerHunt(new HBHunt(configService, "removed", "Removed", HuntState.ACTIVE, 1, "D"));
        assertThat(huntService.getSelectedHunt(onRemoved)).isEqualTo("default");
    }

    @Test
    void remoteChange_keepsTheHeadsOfTheHunts() {
        UUID head = UUID.randomUUID();
        var before = new HBHunt(configService, "xmas", "Xmas", HuntState.ACTIVE, 1, "D");
        before.addHead(head);
        huntService.registerHunt(before);
        when(huntConfigService.loadHunts()).thenReturn(new ArrayList<>(List.of(
                new HBHunt(configService, "xmas", "Xmas", HuntState.ACTIVE, 1, "D"))));
        when(storageService.getHuntVersion()).thenReturn(1L);

        huntService.checkRemoteChanges();

        var after = huntService.getHuntById("xmas");
        assertThat(after).isNotSameAs(before);
        assertThat(after.getHeadUUIDs()).containsExactly(head);
    }

    @Test
    void getSelectedHunt_huntNoLongerRegistered_fallsBackToDefault() {
        UUID player = UUID.randomUUID();
        huntService.setSelectedHunt(player, "gone");

        assertThat(huntService.getSelectedHunt(player)).isEqualTo("default");
    }

    // --- Transfer head ---

    @Test
    void transferHead_movesHeadToTargetHunt() {
        UUID head = UUID.randomUUID();
        HBHunt source = new HBHunt(configService, "source", "Source", HuntState.ACTIVE, 1, "D");
        HBHunt target = new HBHunt(configService, "target", "Target", HuntState.ACTIVE, 2, "D");
        source.addHead(head);

        huntService.registerHunt(source);
        huntService.registerHunt(target);

        HeadLocation hl = new HeadLocation("", head, "source", "world", 0, 0, 0, -1, false, false, new ArrayList<>());
        huntService.transferHead(hl, "target");

        assertThat(source.containsHead(head)).isFalse();
        assertThat(target.containsHead(head)).isTrue();

        verify(huntConfigService).removeLocationFromHunt("source", head);
        verify(huntConfigService).saveLocationInHunt("target", hl);
        verify(storageService).incrementHuntVersion();
    }

    @Test
    void transferHead_targetNotFound_throwsIllegalArgument() {
        huntService.registerHunt(new HBHunt(configService, "source", "S", HuntState.ACTIVE, 1, "D"));

        UUID head = UUID.randomUUID();
        HeadLocation hl = new HeadLocation("", head, "source", "world", 0, 0, 0, -1, false, false, new ArrayList<>());

        assertThatThrownBy(() -> huntService.transferHead(hl, "nonexistent"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("nonexistent");
    }

    @Test
    void transferHead_removedFromSourceHunt() {
        UUID head = UUID.randomUUID();
        HBHunt source = new HBHunt(configService, "source", "Source", HuntState.ACTIVE, 1, "D");
        HBHunt target = new HBHunt(configService, "target", "T", HuntState.ACTIVE, 3, "D");

        source.addHead(head);

        huntService.registerHunt(source);
        huntService.registerHunt(target);

        HeadLocation hl = new HeadLocation("", head, "source", "world", 0, 0, 0, -1, false, false, new ArrayList<>());
        huntService.transferHead(hl, "target");

        assertThat(source.containsHead(head)).isFalse();
        assertThat(target.containsHead(head)).isTrue();

        verify(huntConfigService).removeLocationFromHunt("source", head);
        verify(huntConfigService).saveLocationInHunt("target", hl);
    }

    // --- configOf ---

    @Test
    void configOf_knownHunt_returnsItsConfig() {
        HBHunt hunt = new HBHunt(configService, "halloween", "Halloween", HuntState.ACTIVE, 1, "STONE");
        huntService.registerHunt(hunt);

        assertThat(huntService.configOf("halloween")).isSameAs(hunt.getConfig());
    }

    @Test
    void configOf_unknownOrNullHunt_returnsTheGlobalConfig() {
        when(configService.hintDistanceBlocks()).thenReturn(7);

        assertThat(huntService.configOf("gone").getHintDistance()).isEqualTo(7);
        assertThat(huntService.configOf(null).getHintDistance()).isEqualTo(7);
    }

    @Test
    void transferHead_notifiesTheListeners() {
        HBHunt target = new HBHunt(configService, "target", "Target", HuntState.ACTIVE, 1, "STONE");
        huntService.registerHunt(target);
        HeadLocation head = mock(HeadLocation.class);
        when(head.getHuntId()).thenReturn("default");
        when(head.getUuid()).thenReturn(UUID.randomUUID());
        java.util.List<HeadLocation> notified = new java.util.ArrayList<>();
        huntService.onHeadTransferred(notified::add);

        huntService.transferHead(head, "target");

        assertThat(notified).containsExactly(head);
    }

    @Test
    void changeState_persistsAndNotifiesTheListeners() throws Exception {
        HBHunt hunt = new HBHunt(configService, "hunt1", "Hunt", HuntState.ACTIVE, 1, "STONE");
        huntService.registerHunt(hunt);
        List<HBHunt> notified = new ArrayList<>();
        huntService.onStateChanged(notified::add);

        huntService.changeState(hunt, HuntState.INACTIVE);

        assertThat(hunt.getState()).isEqualTo(HuntState.INACTIVE);
        verify(huntConfigService).saveHunt(hunt);
        verify(storageService).updateHuntStateInDb("hunt1", "INACTIVE");
        verify(storageService).incrementHuntVersion();
        assertThat(notified).containsExactly(hunt);
    }

    @Test
    void changeState_storageError_doesNotNotify() throws Exception {
        HBHunt hunt = new HBHunt(configService, "hunt1", "Hunt", HuntState.ACTIVE, 1, "STONE");
        List<HBHunt> notified = new ArrayList<>();
        huntService.onStateChanged(notified::add);
        doThrow(new InternalException("db down")).when(storageService).updateHuntStateInDb("hunt1", "INACTIVE");

        assertThatThrownBy(() -> huntService.changeState(hunt, HuntState.INACTIVE))
                .isInstanceOf(InternalException.class);

        verify(storageService, never()).incrementHuntVersion();
        assertThat(notified).isEmpty();
    }

    @Test
    void switchState_appliesTheStateWhenTheEventIsNotCancelled() throws Exception {
        HBHunt hunt = new HBHunt(configService, "hunt1", "Hunt", HuntState.ACTIVE, 1, "STONE");

        try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
            bukkit.when(Bukkit::getPluginManager).thenReturn(mock(PluginManager.class));

            assertThat(huntService.switchState(hunt, HuntState.INACTIVE)).isTrue();
        }

        assertThat(hunt.getState()).isEqualTo(HuntState.INACTIVE);
        verify(storageService).updateHuntStateInDb("hunt1", "INACTIVE");
    }

    @Test
    void switchState_cancelledEvent_keepsTheState() throws Exception {
        HBHunt hunt = new HBHunt(configService, "hunt1", "Hunt", HuntState.ACTIVE, 1, "STONE");
        PluginManager pluginManager = mock(PluginManager.class);
        doAnswer(invocation -> {
            ((HuntStateChangeEvent) invocation.getArgument(0)).setCancelled(true);
            return null;
        }).when(pluginManager).callEvent(any(HuntStateChangeEvent.class));

        try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
            bukkit.when(Bukkit::getPluginManager).thenReturn(pluginManager);

            assertThat(huntService.switchState(hunt, HuntState.INACTIVE)).isFalse();
        }

        assertThat(hunt.getState()).isEqualTo(HuntState.ACTIVE);
        verify(storageService, never()).updateHuntStateInDb(anyString(), anyString());
    }
}
