package fr.aerwyn81.headblocks.services.gui.types.settings;

import fr.aerwyn81.headblocks.ServiceRegistry;
import fr.aerwyn81.headblocks.data.HeadLocation;
import fr.aerwyn81.headblocks.data.hunt.HBHunt;
import fr.aerwyn81.headblocks.data.hunt.HuntState;
import fr.aerwyn81.headblocks.data.hunt.setting.HuntConfigKeys;
import fr.aerwyn81.headblocks.services.*;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class HuntSettingsMenuTest {

    @Mock
    private ServiceRegistry registry;
    @Mock
    private HuntService huntService;
    @Mock
    private HuntConfigService huntConfigService;
    @Mock
    private StorageService storageService;
    @Mock
    private HologramService hologramService;
    @Mock
    private HeadService headService;
    @Mock
    private HeadVisualService visualService;
    @Mock
    private HeadVisibilityService visibilityService;
    @Mock
    private LanguageService languageService;
    @Mock
    private ConfigService configService;
    @Mock
    private Player player;

    private HuntSettingsMenu menu;
    private HBHunt hunt;
    private Runnable reopen;

    @BeforeEach
    void setUp() {
        lenient().when(registry.getHuntService()).thenReturn(huntService);
        lenient().when(registry.getHuntConfigService()).thenReturn(huntConfigService);
        lenient().when(registry.getStorageService()).thenReturn(storageService);
        lenient().when(registry.getHologramService()).thenReturn(hologramService);
        lenient().when(registry.getHeadService()).thenReturn(headService);
        lenient().when(registry.getVisualService()).thenReturn(visualService);
        lenient().when(registry.getVisibilityService()).thenReturn(visibilityService);
        lenient().when(registry.getLanguageService()).thenReturn(languageService);
        lenient().when(languageService.message(anyString())).thenReturn("msg");

        hunt = new HBHunt(configService, "easter", "Easter", HuntState.ACTIVE, 1, "EGG");
        lenient().when(huntService.getHuntById("easter")).thenReturn(hunt);
        menu = new HuntSettingsMenu(registry);
        reopen = mock(Runnable.class);
    }

    @Test
    void apply_overridesTheSettingAndSavesTheHunt() {
        menu.apply(player, menu.forHunt("easter"), HuntConfigKeys.HEAD_CLICK_COMMANDS, List.of("say hi"), reopen);

        assertThat(hunt.getConfig().isOverridden(HuntConfigKeys.HEAD_CLICK_COMMANDS)).isTrue();
        assertThat(hunt.getConfig().get(HuntConfigKeys.HEAD_CLICK_COMMANDS)).containsExactly("say hi");
        verify(huntConfigService).saveHunt(hunt);
        verify(storageService).incrementHuntVersion();
        verify(reopen).run();
        verifyNoInteractions(hologramService, visibilityService);
    }

    @Test
    void apply_null_goesBackToConfigYml() {
        hunt.getConfig().set(HuntConfigKeys.HEAD_CLICK_COMMANDS, List.of("say hi"));

        menu.apply(player, menu.forHunt("easter"), HuntConfigKeys.HEAD_CLICK_COMMANDS, null, reopen);

        assertThat(hunt.getConfig().isOverridden(HuntConfigKeys.HEAD_CLICK_COMMANDS)).isFalse();
    }

    @Test
    void apply_emptyList_isKeptAsAnOverride() {
        menu.apply(player, menu.forHunt("easter"), HuntConfigKeys.HEAD_CLICK_COMMANDS, List.of(), reopen);

        assertThat(hunt.getConfig().isOverridden(HuntConfigKeys.HEAD_CLICK_COMMANDS)).isTrue();
        assertThat(hunt.getConfig().get(HuntConfigKeys.HEAD_CLICK_COMMANDS)).isEmpty();
    }

    @Test
    void apply_hologramSetting_reloadsTheHolograms() {
        menu.apply(player, menu.forHunt("easter"), HuntConfigKeys.HOLOGRAMS_FOUND_LINES, List.of("&aFound"), reopen);

        verify(hologramService).unload();
        verify(hologramService).load();
    }

    @Test
    void apply_scale_respawnsTheFloatingHeadsOfTheHunt() {
        var floating = mock(HeadLocation.class);
        var block = mock(HeadLocation.class);
        when(headService.getHeadLocationsForHunt(hunt)).thenReturn(List.of(floating, block));
        when(visualService.isEntityRendered(floating)).thenReturn(true);
        when(visualService.isEntityRendered(block)).thenReturn(false);

        menu.apply(player, menu.forHunt("easter"), HuntConfigKeys.RENDERING_SCALE, 2.0, reopen);

        verify(visualService).respawn(floating);
        verify(visualService, never()).respawn(block);
    }

    @Test
    void apply_hideFoundHeads_refreshesWhatOnlinePlayersSee() {
        menu.apply(player, menu.forHunt("easter"), HuntConfigKeys.HIDE_FOUND_HEADS, true, reopen);

        verify(visibilityService).refreshHiding();
    }

    @Test
    void apply_onADeletedHunt_isRefused() {
        when(huntService.getHuntById("gone")).thenReturn(null);

        menu.apply(player, menu.forHunt("gone"), HuntConfigKeys.SPIN_ENABLED, true, reopen);

        verify(languageService).message("Messages.HuntEditGone");
        verifyNoInteractions(huntConfigService);
        verify(reopen, never()).run();
    }

    @Test
    void draftTarget_keepsTheValueWithoutSavingAnything() {
        var draft = new HBHunt(configService, "new", "New", HuntState.ACTIVE, 1, "EGG");

        menu.apply(player, menu.forDraft(draft, ignored -> {
        }), HuntConfigKeys.SPIN_ENABLED, true, reopen);

        assertThat(draft.getConfig().get(HuntConfigKeys.SPIN_ENABLED)).isTrue();
        verifyNoInteractions(huntConfigService, storageService, hologramService, visibilityService);
        verify(reopen).run();
    }

    @Test
    void apply_spin_reschedulesTheRotationOfTheHunt() {
        menu.apply(player, menu.forHunt("easter"), HuntConfigKeys.SPIN_ENABLED, false, reopen);

        verify(headService).refreshSpin(hunt);
        verify(visualService, never()).respawn(any());
    }
}
