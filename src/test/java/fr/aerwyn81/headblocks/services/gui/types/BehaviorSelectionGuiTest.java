package fr.aerwyn81.headblocks.services.gui.types;

import fr.aerwyn81.headblocks.ServiceRegistry;
import fr.aerwyn81.headblocks.data.hunt.HBHunt;
import fr.aerwyn81.headblocks.data.hunt.HuntPreset;
import fr.aerwyn81.headblocks.data.hunt.HuntSettings;
import fr.aerwyn81.headblocks.data.hunt.HuntState;
import fr.aerwyn81.headblocks.data.hunt.behavior.Behavior;
import fr.aerwyn81.headblocks.data.hunt.behavior.FreeBehavior;
import fr.aerwyn81.headblocks.data.hunt.behavior.ScheduledBehavior;
import fr.aerwyn81.headblocks.data.hunt.behavior.schedule.ScheduleMode;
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
        assertThat(HuntSettingsGui.step(ClickType.LEFT, 1, 10)).isEqualTo(1);
        assertThat(HuntSettingsGui.step(ClickType.SHIFT_LEFT, 1, 10)).isEqualTo(10);
        assertThat(HuntSettingsGui.step(ClickType.RIGHT, 1, 10)).isEqualTo(-1);
        assertThat(HuntSettingsGui.step(ClickType.SHIFT_RIGHT, 1, 10)).isEqualTo(-10);
        assertThat(HuntSettingsGui.speedStep(ClickType.SHIFT_RIGHT)).isEqualTo(-0.05);
    }

    @Test
    void settings_areAppliedToTheHuntConfig() {
        gui.begin(player, "Snow");
        gui.useSettings(player, new HuntSettings(true, 4, 0.75, 10));

        gui.createHunt(player, null, true, 0, false, null);

        var config = created().getConfig();
        assertThat(config.isSpinEnabled()).isTrue();
        assertThat(config.getRevealDistance()).isEqualTo(4);
        assertThat(config.getHeadClickMelodySpeed()).isEqualTo(0.75);
        assertThat(config.getHintDistance()).isEqualTo(10);
    }

    @Test
    void withoutSettings_theHuntInheritsTheGlobalConfig() {
        gui.begin(player, "Plain");

        gui.createHunt(player, null, true, 0, false, null);

        var config = created().getConfig();
        assertThat(config.hasSpinConfig()).isFalse();
        assertThat(config.hasRevealDistance()).isFalse();
        assertThat(config.hasHeadClickMelodySpeed()).isFalse();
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
    void presetSchedule_isPrefilledOnceSoTheEditsSurviveGoingBack() {
        var schedule = (ScheduledBehavior) behavior("scheduled");
        var mode = mock(ScheduleMode.class);
        when(schedule.getScheduleMode()).thenReturn(mode);
        when(huntConfigService.previewPreset("christmas", "xmas", "Xmas")).thenReturn(presetHunt(schedule));
        gui.begin(player, "Xmas");
        gui.usePreset(player, "christmas");

        gui.openScheduleConfig(player, null, true, 0, false);
        gui.openScheduleConfig(player, null, true, 0, false);

        verify(scheduledConfigGui, times(1)).prefill(player.getUniqueId(), mode);
        verify(scheduledConfigGui, times(2)).open(player, null, true, 0, false);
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
        gui.createHunt(player, null, true, 0, false, null);

        assertThat(created().getRequirements()).isSameAs(requirements);
    }

    @Test
    void presetSettingsNotEdited_stillFollowConfigYml() {
        when(huntConfigService.previewPreset("lobby", "lobby1", "Lobby1")).thenReturn(presetHunt());
        when(huntConfigService.createFromPreset("lobby", "lobby1", "Lobby1")).thenReturn(presetHunt());
        gui.begin(player, "Lobby1");
        gui.usePreset(player, "lobby");

        gui.createHunt(player, null, true, 0, false, null);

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
        assertThat(gui.needsScheduleConfig(player.getUniqueId())).isTrue();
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

        gui.createHunt(player, null, true, 0, false, mode);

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

        gui.createHunt(player, null, true, 0, false, null);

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
        gui.createHunt(player, null, true, 0, false, null);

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
        gui.createHunt(player, null, true, 0, false, null);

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
        gui.createHunt(player, null, true, 0, false, null);

        assertThat(created().getRequirements()).isNotSameAs(requirements);
    }
}
