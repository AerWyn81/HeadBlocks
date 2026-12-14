package fr.aerwyn81.headblocks.services.gui.types;

import fr.aerwyn81.headblocks.ServiceRegistry;
import fr.aerwyn81.headblocks.data.hunt.HBHunt;
import fr.aerwyn81.headblocks.data.hunt.HuntPreset;
import fr.aerwyn81.headblocks.data.hunt.HuntState;
import fr.aerwyn81.headblocks.data.hunt.behavior.Behavior;
import fr.aerwyn81.headblocks.data.hunt.behavior.FreeBehavior;
import fr.aerwyn81.headblocks.data.hunt.behavior.ScheduledBehavior;
import fr.aerwyn81.headblocks.data.hunt.behavior.schedule.ScheduleMode;
import fr.aerwyn81.headblocks.data.hunt.setting.HuntConfigKeys;
import fr.aerwyn81.headblocks.services.*;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.plugin.PluginManager;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BehaviorSelectionGuiTest {

    @Mock
    private ServiceRegistry registry;

    @Mock
    private ConfigService configService;

    @Mock
    private LanguageService languageService;

    @Mock
    private HuntConfigService huntConfigService;

    @Mock
    private HuntService huntService;

    @Mock
    private StorageService storageService;

    @Mock
    private SpawnService spawnService;

    @Mock
    private GuiService guiService;

    @Mock
    private TimedConfigGui timedConfigGui;

    @Mock
    private ScheduledConfigGui scheduledConfigGui;

    @Mock
    private Player player;

    private MockedStatic<Bukkit> bukkit;
    private BehaviorSelectionGui gui;

    @BeforeEach
    void setUp() {
        lenient().when(registry.getConfigService()).thenReturn(configService);
        lenient().when(registry.getLanguageService()).thenReturn(languageService);
        lenient().when(registry.getHuntConfigService()).thenReturn(huntConfigService);
        lenient().when(registry.getHuntService()).thenReturn(huntService);
        lenient().when(registry.getStorageService()).thenReturn(storageService);
        lenient().when(registry.getSpawnService()).thenReturn(spawnService);
        lenient().when(registry.getGuiService()).thenReturn(guiService);
        lenient().when(guiService.getTimedConfigManager()).thenReturn(timedConfigGui);
        lenient().when(guiService.getScheduledConfigManager()).thenReturn(scheduledConfigGui);
        lenient().when(languageService.message(anyString())).thenReturn("msg");
        lenient().when(huntConfigService.preset(anyString())).thenAnswer(invocation ->
                new HuntPreset(invocation.getArgument(0), "Preset", "PAPER", List.of(), List.of()));
        lenient().when(player.getUniqueId()).thenReturn(UUID.randomUUID());

        var pluginManager = mock(PluginManager.class);
        bukkit = mockStatic(Bukkit.class);
        bukkit.when(Bukkit::getPluginManager).thenReturn(pluginManager);

        gui = new BehaviorSelectionGui(registry);
    }

    @AfterEach
    void tearDown() {
        bukkit.close();
    }

    private HBHunt created() {
        var captor = ArgumentCaptor.forClass(HBHunt.class);
        verify(huntService).registerHunt(captor.capture());
        return captor.getValue();
    }

    @Test
    void begin_forgetsTheTimedAndScheduledValuesOfAnUnfinishedCreation() {
        gui.begin(player, "Next");

        verify(timedConfigGui).clearState(player.getUniqueId());
        verify(scheduledConfigGui).clearState(player.getUniqueId());
    }

    @Test
    void step_followsTheClick() {
        assertThat(fr.aerwyn81.headblocks.services.gui.types.settings.SettingEditors.step(ClickType.LEFT, 1, 10)).isEqualTo(1);
        assertThat(fr.aerwyn81.headblocks.services.gui.types.settings.SettingEditors.step(ClickType.SHIFT_LEFT, 1, 10)).isEqualTo(10);
        assertThat(fr.aerwyn81.headblocks.services.gui.types.settings.SettingEditors.step(ClickType.RIGHT, 1, 10)).isEqualTo(-1);
        assertThat(fr.aerwyn81.headblocks.services.gui.types.settings.SettingEditors.step(ClickType.SHIFT_RIGHT, 1, 10)).isEqualTo(-10);
    }

    @Test
    void settings_areAppliedToTheHuntConfig() {
        gui.begin(player, "Snow");
        var draft = gui.draftConfig(player);
        draft.set(HuntConfigKeys.SPIN_ENABLED, true);
        draft.set(HuntConfigKeys.RENDERING_REVEAL_DISTANCE, 4);
        draft.set(HuntConfigKeys.HEAD_CLICK_MELODY_SPEED, 0.75);
        draft.set(HuntConfigKeys.HINT_DISTANCE, 10);

        gui.createHunt(player, null, null);

        var config = created().getConfig();
        assertThat(config.isSpinEnabled()).isTrue();
        assertThat(config.getRevealDistance()).isEqualTo(4);
        assertThat(config.getHeadClickMelodySpeed()).isEqualTo(0.75);
        assertThat(config.getHintDistance()).isEqualTo(10);
    }

    @Test
    void withoutSettings_theHuntInheritsTheGlobalConfig() {
        gui.begin(player, "Plain");

        gui.createHunt(player, null, null);

        var config = created().getConfig();
        assertThat(config.isOverridden(HuntConfigKeys.SPIN_ENABLED)).isFalse();
        assertThat(config.isOverridden(HuntConfigKeys.RENDERING_REVEAL_DISTANCE)).isFalse();
        assertThat(config.isOverridden(HuntConfigKeys.HEAD_CLICK_MELODY_SPEED)).isFalse();
    }

    private HBHunt presetHunt(Behavior... behaviors) {
        var hunt = new HBHunt(configService, "xmas", "Xmas", HuntState.ACTIVE, 1, "SNOWBALL");
        var list = new ArrayList<Behavior>();
        list.add(new FreeBehavior());
        list.addAll(List.of(behaviors));
        hunt.setBehaviors(list);
        return hunt;
    }

    private Behavior behavior(String id) {
        var behavior = "scheduled".equals(id) ? mock(ScheduledBehavior.class) : mock(Behavior.class);
        lenient().when(behavior.getId()).thenReturn(id);
        return behavior;
    }

    @Test
    void presetSchedule_isPrefilledWhenThePresetIsLoaded() {
        var schedule = (ScheduledBehavior) behavior("scheduled");
        var mode = mock(ScheduleMode.class);
        when(schedule.getScheduleMode()).thenReturn(mode);
        when(huntConfigService.previewPreset("christmas", "xmas", "Xmas")).thenReturn(presetHunt(schedule));
        gui.begin(player, "Xmas");
        gui.usePreset(player, "christmas");

        verify(scheduledConfigGui, times(1)).prefill(player.getUniqueId(), mode);
    }

    @Test
    void presetRequirements_areShownInTheMenuAndKept() {
        var preview = presetHunt();
        var requirements = mock(fr.aerwyn81.headblocks.data.hunt.requirement.RequirementSet.class);
        preview.setRequirements(requirements);
        when(huntConfigService.previewPreset("arena", "pvp", "Pvp")).thenReturn(preview);
        when(huntConfigService.createFromPreset("arena", "pvp", "Pvp")).thenReturn(presetHunt());
        gui.begin(player, "Pvp");

        gui.usePreset(player, "arena");
        gui.createHunt(player, null, null);

        assertThat(created().getRequirements()).isSameAs(requirements);
    }

    @Test
    void presetSettingsNotEdited_stillFollowConfigYml() {
        when(huntConfigService.previewPreset("lobby", "lobby1", "Lobby1")).thenReturn(presetHunt());
        when(huntConfigService.createFromPreset("lobby", "lobby1", "Lobby1")).thenReturn(presetHunt());
        gui.begin(player, "Lobby1");
        gui.usePreset(player, "lobby");

        gui.createHunt(player, null, null);

        when(configService.renderingRevealDistance()).thenReturn(9);
        assertThat(created().getConfig().getRevealDistance()).isEqualTo(9);
    }

    @Test
    void preset_fillsTheMenuWithoutCreatingTheHunt() {
        var preview = presetHunt(behavior("scheduled"));
        when(huntConfigService.previewPreset("halloween", "xmas", "Xmas")).thenReturn(preview);
        gui.begin(player, "Xmas");

        assertThat(gui.usePreset(player, "halloween")).isTrue();

        assertThat(gui.getSelectedBehaviors(player.getUniqueId())).containsExactly("scheduled");
        verify(huntConfigService, never()).createFromPreset(anyString(), anyString(), anyString());
        verify(huntService, never()).registerHunt(any());
    }

    @Test
    void validatedPreset_createsTheHuntFromItWithTheValidatedSchedule() {
        var schedule = behavior("scheduled");
        when(huntConfigService.previewPreset("halloween", "xmas", "Xmas")).thenReturn(presetHunt(schedule));
        when(huntConfigService.createFromPreset("halloween", "xmas", "Xmas")).thenReturn(presetHunt(schedule));
        gui.begin(player, "Xmas");
        gui.usePreset(player, "halloween");
        var mode = mock(ScheduleMode.class);

        gui.createHunt(player, null, mode);

        var hunt = created();
        assertThat(hunt.getIcon()).isEqualTo("SNOWBALL");
        assertThat(hunt.getBehaviors()).filteredOn(ScheduledBehavior.class::isInstance)
                .singleElement().extracting(b -> ((ScheduledBehavior) b).getScheduleMode()).isEqualTo(mode);
        verify(huntConfigService).saveHunt(hunt);
        assertThat(gui.getSelectedBehaviors(player.getUniqueId())).isNull();
    }

    @Test
    void unselectingABehaviorOfThePreset_dropsIt() {
        var schedule = behavior("scheduled");
        when(huntConfigService.previewPreset("halloween", "xmas", "Xmas")).thenReturn(presetHunt(schedule));
        when(huntConfigService.createFromPreset("halloween", "xmas", "Xmas")).thenReturn(presetHunt(schedule));
        gui.begin(player, "Xmas");
        gui.usePreset(player, "halloween");
        gui.select(player, "scheduled");

        gui.createHunt(player, null, null);

        assertThat(created().getBehaviors()).extracting(Behavior::getId).containsExactly("free");
    }

    @Test
    void unknownPreset_loadsNothing() {
        when(huntConfigService.presetNames()).thenReturn(List.of("lobby"));
        gui.begin(player, "Xmas");

        assertThat(gui.usePreset(player, "nope")).isFalse();

        verify(languageService).message("Messages.HuntPresetNotFound");
        assertThat(gui.getSelectedBehaviors(player.getUniqueId())).isEmpty();
    }

    @Test
    void unloadPreset_comesBackToAnEmptyCreation() {
        var preview = presetHunt(behavior("scheduled"));
        when(huntConfigService.previewPreset("halloween", "xmas", "Xmas")).thenReturn(preview);
        gui.begin(player, "Xmas");
        gui.usePreset(player, "halloween");

        gui.unloadPreset(player);
        gui.createHunt(player, null, null);

        verify(huntConfigService, never()).createFromPreset(anyString(), anyString(), anyString());
        assertThat(created().getBehaviors()).extracting(Behavior::getId).containsExactly("free");
        verify(scheduledConfigGui, times(3)).clearState(player.getUniqueId());
    }

    @Test
    void unloadPreset_dropsTheRequirementsOfThePreset() {
        var requirements = mock(fr.aerwyn81.headblocks.data.hunt.requirement.RequirementSet.class);
        var preview = presetHunt();
        preview.setRequirements(requirements);
        when(huntConfigService.previewPreset("arena", "pvp", "Pvp")).thenReturn(preview);
        gui.begin(player, "Pvp");
        gui.usePreset(player, "arena");

        gui.unloadPreset(player);
        gui.createHunt(player, null, null);

        assertThat(created().getRequirements()).isNotSameAs(requirements);
    }

    @Test
    void anotherPreset_replacesTheRequirementsOfThePreviousOne() {
        var requirements = mock(fr.aerwyn81.headblocks.data.hunt.requirement.RequirementSet.class);
        var arena = presetHunt();
        arena.setRequirements(requirements);
        when(huntConfigService.previewPreset("arena", "pvp", "Pvp")).thenReturn(arena);
        when(huntConfigService.previewPreset("lobby", "pvp", "Pvp")).thenReturn(presetHunt());
        when(huntConfigService.createFromPreset("lobby", "pvp", "Pvp")).thenReturn(presetHunt());
        gui.begin(player, "Pvp");
        gui.usePreset(player, "arena");

        gui.usePreset(player, "lobby");
        gui.createHunt(player, null, null);

        assertThat(created().getRequirements()).isNotSameAs(requirements);
    }

    @Test
    @SuppressWarnings("unchecked")
    void validate_chainsTheTimedThenTheScheduleMenusBeforeCreating() {
        gui.begin(player, "Race");
        gui.select(player, "timed");
        gui.select(player, "scheduled");

        gui.handleValidate(player);
        var timedDone = ArgumentCaptor.forClass(java.util.function.Consumer.class);
        verify(timedConfigGui).open(eq(player), timedDone.capture(), any());
        var plate = mock(org.bukkit.Location.class);
        timedDone.getValue().accept(new TimedConfigGui.TimedDraft(plate, false, 90, true));

        var scheduleDone = ArgumentCaptor.forClass(java.util.function.Consumer.class);
        verify(scheduledConfigGui).open(eq(player), scheduleDone.capture(), any());
        var mode = mock(ScheduleMode.class);
        scheduleDone.getValue().accept(mode);

        var behaviors = created().getBehaviors();
        var timed = behaviors.stream().filter(fr.aerwyn81.headblocks.data.hunt.behavior.TimedBehavior.class::isInstance)
                .map(fr.aerwyn81.headblocks.data.hunt.behavior.TimedBehavior.class::cast).findFirst().orElseThrow();
        assertThat(timed.startPlateLocation()).isSameAs(plate);
        assertThat(timed.limitSeconds()).isEqualTo(90);
        assertThat(timed.repeatable()).isFalse();
        assertThat(timed.resetOnExpire()).isTrue();
        assertThat(behaviors).filteredOn(ScheduledBehavior.class::isInstance)
                .singleElement().extracting(b -> ((ScheduledBehavior) b).getScheduleMode()).isEqualTo(mode);
    }

    @Test
    void validate_withoutTimedNorSchedule_createsRightAway() {
        gui.begin(player, "Plain");

        gui.handleValidate(player);

        verify(timedConfigGui, never()).open(any(), any(), any());
        verify(scheduledConfigGui, never()).open(any(), any(), any());
        assertThat(created().getId()).isEqualTo("plain");
    }
}
