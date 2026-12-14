package fr.aerwyn81.headblocks.commands.list;

import fr.aerwyn81.headblocks.ServiceRegistry;
import fr.aerwyn81.headblocks.data.HeadLocation;
import fr.aerwyn81.headblocks.data.PlayerProfileLight;
import fr.aerwyn81.headblocks.data.head.visual.RenderMode;
import fr.aerwyn81.headblocks.data.hunt.HBHunt;
import fr.aerwyn81.headblocks.data.hunt.HuntConfig;
import fr.aerwyn81.headblocks.data.hunt.HuntState;
import fr.aerwyn81.headblocks.data.hunt.behavior.FreeBehavior;
import fr.aerwyn81.headblocks.data.hunt.behavior.TimedBehavior;
import fr.aerwyn81.headblocks.services.*;
import fr.aerwyn81.headblocks.services.gui.types.BehaviorSelectionGui;
import fr.aerwyn81.headblocks.services.gui.types.HuntEditGui;
import fr.aerwyn81.headblocks.utils.internal.InternalException;
import fr.aerwyn81.headblocks.utils.message.MessageUtils;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.PluginManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class HBHuntCommandTest {

    private static HBHunt huntMock() {
        return mock(HBHunt.class, invocation -> {
            if ("getDisplayName".equals(invocation.getMethod().getName())) {
                Object id = ((HBHunt) invocation.getMock()).getId();
                return id == null ? "" : id;
            }
            return RETURNS_DEFAULTS.answer(invocation);
        });
    }

    @Mock
    private ServiceRegistry registry;

    @Mock
    private HuntService huntService;

    @Mock
    private StorageService storageService;

    @Mock
    private LanguageService languageService;

    @Mock
    private ConfigService configService;

    @Mock
    private HeadService headService;

    @Mock
    private HuntConfigService huntConfigService;

    @Mock
    private GuiService guiService;

    @Mock
    private AreaEnforcementService areaEnforcementService;

    @Mock
    private CommandSender consoleSender;

    @Mock
    private Player playerSender;

    private Hunt huntCommand;

    @BeforeEach
    void setUp() {
        var headVisualServiceMock = mock(HeadVisualService.class);
        lenient().when(registry.getVisualService()).thenReturn(headVisualServiceMock);
        lenient().when(registry.getSpawnService()).thenReturn(mock(SpawnService.class));
        lenient().when(registry.getHuntService()).thenReturn(huntService);
        lenient().when(registry.getStorageService()).thenReturn(storageService);
        lenient().when(registry.getLanguageService()).thenReturn(languageService);
        lenient().when(registry.getConfigService()).thenReturn(configService);
        lenient().when(registry.getHeadService()).thenReturn(headService);
        lenient().when(registry.getHuntConfigService()).thenReturn(huntConfigService);
        lenient().when(registry.getGuiService()).thenReturn(guiService);
        lenient().when(registry.getAreaEnforcementService()).thenReturn(areaEnforcementService);

        lenient().when(languageService.message(anyString())).thenReturn("mock-message");
        lenient().when(languageService.message(anyString(), anyString())).thenReturn("mock-message");

        huntCommand = new Hunt(registry);
    }

    // --- No subcommand ---

    @Test
    void noSubcommand_sendsUsage() {
        huntCommand.perform(consoleSender, new String[]{"hunt"});

        verify(languageService).message("Messages.HuntUsage");
    }

    // --- Unknown subcommand ---

    @Test
    void unknownSubcommand_sendsUsage() {
        huntCommand.perform(consoleSender, new String[]{"hunt", "unknown"});

        verify(languageService).message("Messages.HuntUsage");
    }

    // ==================== CREATE ====================

    @Nested
    class Create {
        @Test
        void noName_usesTheFirstFreeNumber() {
            when(huntService.getHuntNames()).thenReturn(java.util.List.of("default"));
            var behaviorGui = mock(BehaviorSelectionGui.class);
            when(guiService.getBehaviorSelectionManager()).thenReturn(behaviorGui);

            huntCommand.perform(playerSender, new String[]{"hunt", "create"});

            verify(behaviorGui).open(playerSender, "1");
        }

        @Test
        void noName_skipsNumbersAlreadyTaken() {
            when(huntService.getHuntNames()).thenReturn(java.util.List.of("1", "2", "4"));
            var behaviorGui = mock(BehaviorSelectionGui.class);
            when(guiService.getBehaviorSelectionManager()).thenReturn(behaviorGui);

            huntCommand.perform(playerSender, new String[]{"hunt", "create"});

            verify(behaviorGui).open(playerSender, "3");
        }

        @Test
        void invalidName_sendsError() {
            huntCommand.perform(consoleSender, new String[]{"hunt", "create", "bad name!"});

            verify(languageService).message("Messages.HuntInvalidName");
        }

        @Test
        void duplicateName_sendsError() {
            when(huntService.getHuntNames()).thenReturn(java.util.List.of("existing"));

            huntCommand.perform(consoleSender, new String[]{"hunt", "create", "existing"});

            verify(languageService).message("Messages.HuntAlreadyExists");
        }

        @Test
        void playerSender_opensGui() {
            when(huntService.getHuntNames()).thenReturn(java.util.List.of());
            var behaviorGui = mock(BehaviorSelectionGui.class);
            when(guiService.getBehaviorSelectionManager()).thenReturn(behaviorGui);

            huntCommand.perform(playerSender, new String[]{"hunt", "create", "newHunt"});

            verify(behaviorGui).open(playerSender, "newHunt");
        }

        @Test
        void consoleSender_createsDirectly() throws InternalException {
            when(huntService.getHuntNames()).thenReturn(java.util.List.of());

            try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
                PluginManager pm = mock(PluginManager.class);
                bukkit.when(Bukkit::getPluginManager).thenReturn(pm);

                huntCommand.perform(consoleSender, new String[]{"hunt", "create", "testHunt"});

                verify(huntConfigService).saveHunt(any());
                verify(storageService).createHuntInDb("testhunt", "testHunt", "ACTIVE");
                verify(huntService).registerHunt(any());
                verify(storageService).incrementHuntVersion();
            }
        }

        @Test
        void playerSender_withPreset_createsAndSelectsTheHunt() throws InternalException {
            when(huntService.getHuntNames()).thenReturn(java.util.List.of());
            when(playerSender.getUniqueId()).thenReturn(java.util.UUID.randomUUID());
            HBHunt created = huntMock();
            when(created.getId()).thenReturn("xmas");
            when(created.getState()).thenReturn(HuntState.ACTIVE);
            when(huntConfigService.createFromPreset("seasonal", "xmas", "Xmas")).thenReturn(created);

            var pluginManager = mock(PluginManager.class);
            try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
                bukkit.when(Bukkit::getPluginManager).thenReturn(pluginManager);

                huntCommand.perform(playerSender, new String[]{"hunt", "create", "Xmas", "seasonal"});
            }

            verify(guiService, never()).getBehaviorSelectionManager();
            verify(huntConfigService).saveHunt(created);
            verify(storageService).createHuntInDb("xmas", "xmas", "ACTIVE");
            verify(huntService).registerHunt(created);
            verify(huntService).setSelectedHunt(playerSender.getUniqueId(), "xmas");
        }

        @Test
        void unknownPreset_listsTheAvailableOnes() {
            when(huntService.getHuntNames()).thenReturn(java.util.List.of());
            when(huntConfigService.presetNames()).thenReturn(java.util.List.of("classic", "seasonal"));

            huntCommand.perform(consoleSender, new String[]{"hunt", "create", "x", "nope"});

            verify(languageService).message("Messages.HuntPresetNotFound");
            verify(huntConfigService, never()).saveHunt(any());
            verify(huntService, never()).registerHunt(any());
        }

        @Test
        void cancelledCreation_fromPreset_dropsThePreparedFile() {
            when(huntService.getHuntNames()).thenReturn(java.util.List.of());
            HBHunt created = huntMock();
            when(huntConfigService.createFromPreset("classic", "x", "x")).thenReturn(created);

            try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
                PluginManager pm = mock(PluginManager.class);
                bukkit.when(Bukkit::getPluginManager).thenReturn(pm);
                doAnswer(invocation -> {
                    ((fr.aerwyn81.headblocks.api.events.HuntCreateEvent) invocation.getArgument(0)).setCancelled(true);
                    return null;
                }).when(pm).callEvent(any());

                huntCommand.perform(consoleSender, new String[]{"hunt", "create", "x", "classic"});
            }

            verify(huntConfigService).deleteHuntFile("x");
            verify(huntConfigService, never()).saveHunt(any());
        }
    }

    // ==================== PLACE ====================

    @Nested
    class Place {
        private HBHunt hunt;

        @BeforeEach
        void setUp() {
            hunt = new HBHunt(configService, "event", "Event", HuntState.ACTIVE, 1, "D");
            lenient().when(huntService.getHuntById("event")).thenReturn(hunt);
            lenient().when(configService.placementMaxPerCommand()).thenReturn(1000);
        }

        @Test
        void console_isRefused() {
            huntCommand.perform(consoleSender, new String[]{"hunt", "place", "event", "5"});

            verify(languageService).message("Messages.PlayerOnly");
        }

        @Test
        void invalidCount_showsTheUsage() {
            huntCommand.perform(playerSender, new String[]{"hunt", "place", "event", "zero"});

            verify(languageService).message("Messages.HuntPlaceUsage");
        }

        @Test
        void tooManyHeads_isRefused() {
            huntCommand.perform(playerSender, new String[]{"hunt", "place", "event", "1001"});

            verify(languageService).message("Messages.HuntPlaceTooMany");
            verify(languageService, never()).message("Messages.HuntPlaceStarted");
        }

        @Test
        void huntWithoutArea_isRefused() {
            huntCommand.perform(playerSender, new String[]{"hunt", "place", "event", "5"});

            verify(languageService).message("Messages.HuntPlaceNoArea");
        }

        @Test
        void spawnHunt_isRefused() {
            hunt.setBehaviors(java.util.List.of(fr.aerwyn81.headblocks.data.hunt.behavior.SpawnBehaviors.area(registry)));

            huntCommand.perform(playerSender, new String[]{"hunt", "place", "event", "5"});

            verify(languageService).message("Messages.HuntPlaceSpawnHunt");
        }

        @Test
        void tabCompletion_offersTheOptions() {
            assertThat(huntCommand.tabComplete(playerSender, new String[]{"hunt", "place", "event", "5", "o"}))
                    .containsExactly("on:");
        }
    }

    // ==================== DELETE ====================

    @Nested
    class Delete {
        @Test
        void noArgs_sendsUsage() {
            huntCommand.perform(consoleSender, new String[]{"hunt", "delete"});

            verify(languageService).message("Messages.HuntUsage");
        }

        @Test
        void deleteDefault_refused() {
            huntCommand.perform(consoleSender, new String[]{"hunt", "delete", "default"});

            verify(languageService).message("Messages.HuntCannotDeleteDefault");
        }

        @Test
        void huntNotFound_sendsError() {
            when(huntService.getHuntById("nonexistent")).thenReturn(null);

            huntCommand.perform(consoleSender, new String[]{"hunt", "delete", "nonexistent"});

            verify(languageService).message("Messages.HuntNotFound");
        }

        @Test
        void noConfirmFlag_sendsConfirmMessage() {
            HBHunt hunt = huntMock();
            when(hunt.getHeadCount()).thenReturn(5);
            when(huntService.getHuntById("myhunt")).thenReturn(hunt);

            huntCommand.perform(consoleSender, new String[]{"hunt", "delete", "myhunt"});

            verify(languageService).message("Messages.HuntDeleteConfirm");
        }

        @Test
        void fallbackWithoutKeepHeads_sendsError() {
            HBHunt hunt = huntMock();
            when(huntService.getHuntById("myhunt")).thenReturn(hunt);

            huntCommand.perform(consoleSender, new String[]{"hunt", "delete", "myhunt", "--fallback", "other"});

            verify(languageService).message("Messages.HuntDeleteFallbackRequiresKeepHeads");
        }

        @Test
        void keepHeadsConfirm_removesStartPlate() {
            World world = mock(World.class);
            Block plateBlock = mock(Block.class);
            Location plate = mock(Location.class);
            when(plate.getWorld()).thenReturn(world);
            when(plate.getBlock()).thenReturn(plateBlock);

            TimedBehavior timed = mock(TimedBehavior.class);
            when(timed.startPlateLocation()).thenReturn(plate);

            HBHunt hunt = huntMock();
            when(hunt.getBehaviors()).thenReturn(java.util.List.of(timed));
            when(hunt.getHeadUUIDs()).thenReturn(java.util.Set.of());
            when(huntService.getHuntById("myhunt")).thenReturn(hunt);

            try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
                var pluginManagerMock = mock(PluginManager.class);
                bukkit.when(Bukkit::getPluginManager).thenReturn(pluginManagerMock);

                huntCommand.perform(consoleSender, new String[]{"hunt", "delete", "myhunt", "--keepheads", "--confirm"});
            }

            verify(plateBlock).setType(Material.AIR);
        }

        @Test
        void keepHeadsConfirm_withFallbackNotFound_sendsError() {
            HBHunt hunt = huntMock();
            when(huntService.getHuntById("myhunt")).thenReturn(hunt);
            when(huntService.getHuntById("nonexistent")).thenReturn(null);

            huntCommand.perform(consoleSender, new String[]{"hunt", "delete", "myhunt", "--keepheads", "--fallback", "nonexistent"});

            verify(languageService).message("Messages.HuntDeleteFallbackNotFound");
        }
    }

    // ==================== ENABLE / DISABLE ====================

    @Nested
    class EnableDisable {
        @Test
        void enableNoArgs_sendsUsage() {
            huntCommand.perform(consoleSender, new String[]{"hunt", "enable"});

            verify(languageService).message("Messages.HuntUsage");
        }

        @Test
        void enableHuntNotFound_sendsError() {
            when(huntService.getHuntById("nope")).thenReturn(null);

            huntCommand.perform(consoleSender, new String[]{"hunt", "enable", "nope"});

            verify(languageService).message("Messages.HuntNotFound");
        }

        @Test
        void enableAlreadyActive_sendsError() {
            HBHunt hunt = huntMock();
            when(hunt.isActive()).thenReturn(true);
            when(huntService.getHuntById("myhunt")).thenReturn(hunt);

            huntCommand.perform(consoleSender, new String[]{"hunt", "enable", "myhunt"});

            verify(languageService).message("Messages.HuntAlreadyActive");
        }

        @Test
        void enableSuccess() throws InternalException {
            HBHunt hunt = huntMock();
            when(hunt.isActive()).thenReturn(false);
            when(huntService.getHuntById("myhunt")).thenReturn(hunt);
            when(huntService.switchState(hunt, HuntState.ACTIVE)).thenReturn(true);

            huntCommand.perform(consoleSender, new String[]{"hunt", "enable", "myhunt"});

            verify(languageService).message("Messages.HuntEnabled");
        }

        @Test
        void disableNoArgs_sendsUsage() {
            huntCommand.perform(consoleSender, new String[]{"hunt", "disable"});

            verify(languageService).message("Messages.HuntUsage");
        }

        @Test
        void disableAlreadyInactive_sendsError() {
            HBHunt hunt = huntMock();
            when(hunt.isActive()).thenReturn(false);
            when(huntService.getHuntById("myhunt")).thenReturn(hunt);

            huntCommand.perform(consoleSender, new String[]{"hunt", "disable", "myhunt"});

            verify(languageService).message("Messages.HuntAlreadyInactive");
        }

        @Test
        void disableSuccess() throws InternalException {
            HBHunt hunt = huntMock();
            when(hunt.isActive()).thenReturn(true);
            when(huntService.getHuntById("myhunt")).thenReturn(hunt);
            when(huntService.switchState(hunt, HuntState.INACTIVE)).thenReturn(true);

            huntCommand.perform(consoleSender, new String[]{"hunt", "disable", "myhunt"});

            verify(languageService).message("Messages.HuntDisabled");
        }
    }

    // ==================== LIST ====================

    @Nested
    class ListCmd {
        @Test
        void emptyList_sendsMessage() {
            when(huntService.getAllHunts()).thenReturn(java.util.List.of());

            huntCommand.perform(consoleSender, new String[]{"hunt", "list"});

            verify(languageService).message("Messages.HuntListEmpty");
        }

        @Test
        void nonEmptyList_sendsEntries() {
            HBHunt hunt = huntMock();
            when(hunt.getId()).thenReturn("myhunt");
            when(hunt.getDisplayName()).thenReturn("My Hunt");
            when(hunt.getState()).thenReturn(HuntState.ACTIVE);
            when(hunt.getHeadCount()).thenReturn(5);

            when(huntService.getAllHunts()).thenReturn(java.util.List.of(hunt));

            huntCommand.perform(consoleSender, new String[]{"hunt", "list"});

            verify(consoleSender, times(2)).sendMessage(anyString());
        }
    }

    @Nested
    class Edit {
        @Test
        void withoutTheEditPermission_isRefused() {
            when(playerSender.hasPermission("headblocks.admin.edit")).thenReturn(false);

            huntCommand.perform(playerSender, new String[]{"hunt", "edit", "myhunt"});

            verify(languageService).message("Messages.NoPermission");
            verify(guiService, never()).getHuntEditGui();
        }

        @Test
        void fromTheConsole_isPlayerOnly() {
            huntCommand.perform(consoleSender, new String[]{"hunt", "edit", "myhunt"});

            verify(languageService).message("Messages.PlayerOnly");
        }

        @Test
        void withoutAHunt_sendsUsage() {
            when(playerSender.hasPermission("headblocks.admin.edit")).thenReturn(true);

            huntCommand.perform(playerSender, new String[]{"hunt", "edit"});

            verify(languageService).message("Messages.HuntEditUsage");
        }

        @Test
        void unknownHunt_sendsNotFound() {
            when(playerSender.hasPermission("headblocks.admin.edit")).thenReturn(true);

            huntCommand.perform(playerSender, new String[]{"hunt", "edit", "nope"});

            verify(languageService).message("Messages.HuntNotFound");
        }

        @Test
        void opensTheEditMenuOfTheHunt() {
            when(playerSender.hasPermission("headblocks.admin.edit")).thenReturn(true);
            when(huntService.getHuntById("myhunt")).thenReturn(huntMock());
            var editGui = mock(HuntEditGui.class);
            when(guiService.getHuntEditGui()).thenReturn(editGui);

            huntCommand.perform(playerSender, new String[]{"hunt", "EDIT", "MyHunt"});

            verify(editGui).open(playerSender, "myhunt");
        }

        @Test
        void list_forAnEditor_sendsClickableLines() {
            HBHunt hunt = huntMock();
            when(hunt.getId()).thenReturn("myhunt");
            when(hunt.getState()).thenReturn(HuntState.ACTIVE);
            when(huntService.getAllHunts()).thenReturn(java.util.List.of(hunt));
            when(playerSender.hasPermission("headblocks.admin.edit")).thenReturn(true);
            var spigot = mock(Player.Spigot.class);
            when(playerSender.spigot()).thenReturn(spigot);

            huntCommand.perform(playerSender, new String[]{"hunt", "list"});

            var captor = org.mockito.ArgumentCaptor.forClass(net.md_5.bungee.api.chat.BaseComponent.class);
            verify(spigot).sendMessage(captor.capture());
            assertThat(captor.getValue().getClickEvent().getValue()).isEqualTo("/hb hunt edit myhunt");
        }

        @Test
        void list_withoutTheEditPermission_sendsPlainLines() {
            HBHunt hunt = huntMock();
            when(hunt.getId()).thenReturn("myhunt");
            when(hunt.getState()).thenReturn(HuntState.ACTIVE);
            when(huntService.getAllHunts()).thenReturn(java.util.List.of(hunt));
            when(playerSender.hasPermission("headblocks.admin.edit")).thenReturn(false);

            huntCommand.perform(playerSender, new String[]{"hunt", "list"});

            verify(playerSender, times(2)).sendMessage(anyString());
            verify(playerSender, never()).spigot();
        }

        @Test
        void tabComplete_offersEditAndTheHuntNames() {
            when(huntService.getHuntNames()).thenReturn(java.util.List.of("default", "easter"));

            assertThat(huntCommand.tabComplete(playerSender, new String[]{"hunt", "ed"})).containsExactly("edit");
            assertThat(huntCommand.tabComplete(playerSender, new String[]{"hunt", "edit", "ea"})).containsExactly("easter");
        }
    }

    // ==================== RENDERING ====================

    @Nested
    class Rendering {

        private HeadVisualService visualService;
        private HBHunt hunt;

        @BeforeEach
        void setUpRendering() {
            visualService = mock(HeadVisualService.class);
            lenient().when(registry.getVisualService()).thenReturn(visualService);
            hunt = new HBHunt(configService, "halloween", "Halloween", HuntState.ACTIVE, 1, "STONE");
            lenient().when(huntService.getHuntById("halloween")).thenReturn(hunt);
            lenient().when(configService.renderingMode()).thenReturn(RenderMode.BLOCK);
        }

        @Test
        void missingHunt_sendsUsage() {
            huntCommand.perform(consoleSender, new String[]{"hunt", "rendering"});

            verify(languageService).message("Messages.HuntRenderingUsage");
        }

        @Test
        void unknownHunt_sendsNotFound() {
            huntCommand.perform(consoleSender, new String[]{"hunt", "rendering", "nope"});

            verify(languageService).message("Messages.HuntNotFound");
        }

        @Test
        void withoutMode_showsTheCurrentOne() {
            huntCommand.perform(consoleSender, new String[]{"hunt", "rendering", "halloween"});

            verify(languageService).message("Messages.HuntRenderingCurrent");
            verifyNoInteractions(visualService);
        }

        @Test
        void invalidMode_sendsUsage() {
            huntCommand.perform(consoleSender, new String[]{"hunt", "rendering", "halloween", "floating"});

            verify(languageService).message("Messages.HuntRenderingUsage");
            verifyNoInteractions(visualService);
        }

        @Test
        @SuppressWarnings("unchecked")
        void validMode_convertsAndReports() {
            doAnswer(invocation -> {
                ((java.util.function.Consumer<HeadVisualService.ConversionReport>) invocation.getArgument(2))
                        .accept(new HeadVisualService.ConversionReport());
                return null;
            }).when(visualService).convertHunt(eq(hunt), eq(RenderMode.DISPLAY), any());

            huntCommand.perform(consoleSender, new String[]{"hunt", "rendering", "halloween", "display"});

            verify(languageService).message("Messages.HuntRenderingInProgress");
            verify(languageService).message("Messages.HuntRenderingDone");
            verify(storageService).incrementHuntVersion();
        }

        @Test
        void tabCompletion_offersTheModes() {
            assertThat(huntCommand.tabComplete(consoleSender, new String[]{"hunt", "rendering", "halloween", "d"}))
                    .containsExactly("display");
        }
    }

    // ==================== INFO ====================

    @Nested
    class Info {
        @Test
        void noArgs_sendsUsage() {
            huntCommand.perform(consoleSender, new String[]{"hunt", "info"});

            verify(languageService).message("Messages.HuntUsage");
        }

        @Test
        void huntNotFound_sendsError() {
            when(huntService.getHuntById("nope")).thenReturn(null);

            huntCommand.perform(consoleSender, new String[]{"hunt", "info", "nope"});

            verify(languageService).message("Messages.HuntNotFound");
        }

        @Test
        void success_sendsInfo() throws InternalException {
            HBHunt hunt = huntMock();
            when(hunt.getId()).thenReturn("myhunt");
            when(hunt.getDisplayName()).thenReturn("My Hunt");
            when(hunt.getState()).thenReturn(HuntState.ACTIVE);
            when(hunt.getPriority()).thenReturn(1);
            when(hunt.getHeadCount()).thenReturn(3);
            when(hunt.getBehaviors()).thenReturn(java.util.List.of(new FreeBehavior()));
            HuntConfig huntConfig = mock(HuntConfig.class);
            when(huntConfig.getRenderMode()).thenReturn(RenderMode.DISPLAY);
            when(hunt.getConfig()).thenReturn(huntConfig);
            when(huntService.getHuntById("myhunt")).thenReturn(hunt);
            when(storageService.getTopPlayersForHunt("myhunt")).thenReturn(new LinkedHashMap<>());

            huntCommand.perform(consoleSender, new String[]{"hunt", "info", "myhunt"});

            verify(consoleSender, atLeast(8)).sendMessage(anyString());
            verify(languageService).message("Messages.HuntInfoRendering");
        }
    }

    // ==================== SELECT ====================

    @Nested
    class Select {
        @Test
        void fromConsole_refused() {
            huntCommand.perform(consoleSender, new String[]{"hunt", "select", "myhunt"});

            verify(languageService).message("Messages.PlayerOnly");
        }

        @Test
        void noHuntArg_clearsSelection() {
            UUID playerUuid = UUID.randomUUID();
            when(playerSender.getUniqueId()).thenReturn(playerUuid);

            huntCommand.perform(playerSender, new String[]{"hunt", "select"});

            verify(huntService).clearSelectedHunt(playerUuid);
        }

        @Test
        void huntNotFound_sendsError() {
            when(huntService.getHuntById("nope")).thenReturn(null);

            huntCommand.perform(playerSender, new String[]{"hunt", "select", "nope"});

            verify(languageService).message("Messages.HuntNotFound");
        }

        @Test
        void success_setsSelection() {
            UUID playerUuid = UUID.randomUUID();
            when(playerSender.getUniqueId()).thenReturn(playerUuid);
            var huntMock = huntMock();
            when(huntService.getHuntById("myhunt")).thenReturn(huntMock);

            huntCommand.perform(playerSender, new String[]{"hunt", "select", "myhunt"});

            verify(huntService).setSelectedHunt(playerUuid, "myhunt");
        }
    }

    // ==================== ACTIVE ====================

    @Nested
    class Active {
        @Test
        void fromConsole_refused() {
            huntCommand.perform(consoleSender, new String[]{"hunt", "active"});

            verify(languageService).message("Messages.PlayerOnly");
        }

        @Test
        void showsActiveSelection() {
            UUID playerUuid = UUID.randomUUID();
            when(playerSender.getUniqueId()).thenReturn(playerUuid);
            when(huntService.getSelectedHunt(playerUuid)).thenReturn("myhunt");

            huntCommand.perform(playerSender, new String[]{"hunt", "active"});

            verify(languageService).message("Messages.HuntActiveSelection");
        }
    }

    // ==================== TRANSFER ====================

    @Nested
    class Transfer {
        @Test
        void noArgs_sendsUsage() {
            huntCommand.perform(consoleSender, new String[]{"hunt", "transfer"});

            verify(languageService).message("Messages.HuntUsage");
        }

        @Test
        void invalidUuid_sendsError() {
            huntCommand.perform(consoleSender, new String[]{"hunt", "transfer", "not-a-uuid", "myhunt"});

            verify(languageService).message("Messages.HuntHeadNotFound");
        }

        @Test
        void headNotFound_sendsError() {
            UUID headUuid = UUID.randomUUID();
            when(headService.getHeadByUUID(headUuid)).thenReturn(null);

            huntCommand.perform(consoleSender, new String[]{"hunt", "transfer", headUuid.toString(), "myhunt"});

            verify(languageService).message("Messages.HuntHeadNotFound");
        }

        @Test
        void huntNotFound_sendsError() {
            UUID headUuid = UUID.randomUUID();
            HeadLocation hl = mock(HeadLocation.class);
            when(headService.getHeadByUUID(headUuid)).thenReturn(hl);
            when(huntService.huntExists("nope")).thenReturn(false);

            huntCommand.perform(consoleSender, new String[]{"hunt", "transfer", headUuid.toString(), "nope"});

            verify(languageService).message("Messages.HuntNotFound");
        }

        @Test
        void success_transfersHead() {
            UUID headUuid = UUID.randomUUID();
            HeadLocation hl = mock(HeadLocation.class);
            when(hl.getNameOrUuid()).thenReturn("head1");
            when(headService.getHeadByUUID(headUuid)).thenReturn(hl);
            when(huntService.huntExists("myhunt")).thenReturn(true);
            HBHunt target = huntMock();
            when(target.getId()).thenReturn("myhunt");
            when(huntService.getHuntById("myhunt")).thenReturn(target);

            huntCommand.perform(consoleSender, new String[]{"hunt", "transfer", headUuid.toString(), "myhunt"});

            verify(huntService).transferHead(hl, "myhunt");
        }
    }

    // ==================== PROGRESS ====================

    @Nested
    class ProgressCmd {
        @Test
        void noArgs_sendsUsage() {
            huntCommand.perform(consoleSender, new String[]{"hunt", "progress"});

            verify(languageService).message("Messages.HuntUsage");
        }

        @Test
        void huntNotFound_sendsError() {
            when(huntService.getHuntById("nope")).thenReturn(null);

            huntCommand.perform(consoleSender, new String[]{"hunt", "progress", "nope"});

            verify(languageService).message("Messages.HuntNotFound");
        }

        @Test
        void consoleWithoutPlayerName_refused() {
            HBHunt hunt = huntMock();
            when(huntService.getHuntById("myhunt")).thenReturn(hunt);

            huntCommand.perform(consoleSender, new String[]{"hunt", "progress", "myhunt"});

            verify(languageService).message("Messages.PlayerOnly");
        }

        @Test
        void success_withPlayerName() throws InternalException {
            HBHunt hunt = huntMock();
            when(hunt.getConfig()).thenReturn(new HuntConfig(configService));
            when(hunt.getId()).thenReturn("myhunt");
            when(hunt.getDisplayName()).thenReturn("My Hunt");
            when(hunt.getTargetCount()).thenReturn(5);
            when(huntService.getHuntById("myhunt")).thenReturn(hunt);

            UUID playerUuid = UUID.randomUUID();
            when(storageService.getPlayerByName("TestPlayer"))
                    .thenReturn(new PlayerProfileLight(playerUuid, "TestPlayer", ""));
            when(storageService.getHeadsPlayerForHunt(playerUuid, "myhunt"))
                    .thenReturn(new ArrayList<>(java.util.List.of(UUID.randomUUID(), UUID.randomUUID())));
            when(configService.progressBarBars()).thenReturn(10);
            when(configService.progressBarSymbol()).thenReturn("|");
            when(configService.progressBarCompletedColor()).thenReturn("&a");
            when(configService.progressBarNotCompletedColor()).thenReturn("&c");

            try (MockedStatic<MessageUtils> mu = mockStatic(MessageUtils.class)) {
                mu.when(() -> MessageUtils.createProgressBar(anyInt(), anyInt(), any(HuntConfig.class))).thenCallRealMethod();
                mu.when(() -> MessageUtils.createProgressBar(anyInt(), anyInt(), anyInt(), anyString(), anyString(), anyString()))
                        .thenReturn("[||||||----]");

                huntCommand.perform(consoleSender, new String[]{"hunt", "progress", "myhunt", "TestPlayer"});

                verify(consoleSender).sendMessage(anyString());
            }
        }
    }

    // ==================== TOP ====================

    @Nested
    class TopCmd {
        @Test
        void noArgs_sendsUsage() {
            huntCommand.perform(consoleSender, new String[]{"hunt", "top"});

            verify(languageService).message("Messages.HuntUsage");
        }

        @Test
        void huntNotFound_sendsError() {
            when(huntService.getHuntById("nope")).thenReturn(null);

            huntCommand.perform(consoleSender, new String[]{"hunt", "top", "nope"});

            verify(languageService).message("Messages.HuntNotFound");
        }

        @Test
        void emptyTop_sendsMessage() throws InternalException {
            HBHunt hunt = huntMock();
            when(huntService.getHuntById("myhunt")).thenReturn(hunt);
            when(storageService.getTopPlayersForHunt("myhunt")).thenReturn(new LinkedHashMap<>());

            huntCommand.perform(consoleSender, new String[]{"hunt", "top", "myhunt"});

            verify(languageService).message("Messages.TopEmpty");
        }

        @Test
        void success_showsEntries() throws InternalException {
            HBHunt hunt = huntMock();
            when(hunt.getId()).thenReturn("myhunt");
            when(hunt.getDisplayName()).thenReturn("My Hunt");
            when(huntService.getHuntById("myhunt")).thenReturn(hunt);

            LinkedHashMap<PlayerProfileLight, Integer> top = new LinkedHashMap<>();
            top.put(new PlayerProfileLight(UUID.randomUUID(), "Player1", ""), 10);
            top.put(new PlayerProfileLight(UUID.randomUUID(), "Player2", ""), 5);
            when(storageService.getTopPlayersForHunt("myhunt")).thenReturn(top);

            try (MockedStatic<MessageUtils> mu = mockStatic(MessageUtils.class)) {
                mu.when(() -> MessageUtils.colorize(anyString())).thenAnswer(i -> i.getArgument(0));

                huntCommand.perform(consoleSender, new String[]{"hunt", "top", "myhunt"});

                // header + 2 entries = at least 3 messages
                verify(consoleSender, atLeast(3)).sendMessage(anyString());
            }
        }
    }

    // ==================== RESET ====================

    @Nested
    class ResetCmd {
        @Test
        void noArgs_sendsUsage() {
            huntCommand.perform(consoleSender, new String[]{"hunt", "reset"});

            verify(languageService).message("Messages.HuntUsage");
        }

        @Test
        void huntNotFound_sendsError() {
            when(huntService.getHuntById("nope")).thenReturn(null);

            huntCommand.perform(consoleSender, new String[]{"hunt", "reset", "nope", "TestPlayer"});

            verify(languageService).message("Messages.HuntNotFound");
        }

        @Test
        void playerNotFound_sendsError() throws InternalException {
            HBHunt hunt = huntMock();
            when(huntService.getHuntById("myhunt")).thenReturn(hunt);
            when(storageService.getPlayerByName("Nobody")).thenReturn(null);

            huntCommand.perform(consoleSender, new String[]{"hunt", "reset", "myhunt", "Nobody"});

            verify(languageService).message("Messages.PlayerNotFound", "Nobody");
        }

        @Test
        void success_resetsPlayer() throws InternalException {
            HBHunt hunt = huntMock();
            when(huntService.getHuntById("myhunt")).thenReturn(hunt);

            UUID playerUuid = UUID.randomUUID();
            when(storageService.getPlayerByName("TestPlayer"))
                    .thenReturn(new PlayerProfileLight(playerUuid, "TestPlayer", ""));

            try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
                bukkit.when(() -> Bukkit.getPlayer(playerUuid)).thenReturn(null);

                huntCommand.perform(consoleSender, new String[]{"hunt", "reset", "myhunt", "TestPlayer"});

                verify(storageService).resetPlayerHunt(playerUuid, "myhunt");
            }
        }
    }

    // ==================== TAB COMPLETION ====================

    @Nested
    class TabCompletion {
        @Test
        void firstArg_returnsSubcommands() {
            ArrayList<String> result = huntCommand.tabComplete(consoleSender, new String[]{"hunt", ""});

            assertThat(result).contains("create", "delete", "enable", "disable", "list", "info",
                    "select", "active", "set", "assign", "transfer", "progress", "top", "reset");
        }

        @Test
        void createThirdArg_returnsThePresets() {
            when(huntConfigService.presetNames()).thenReturn(java.util.List.of("classic", "seasonal", "trail"));

            ArrayList<String> result = huntCommand.tabComplete(consoleSender, new String[]{"hunt", "create", "x", "s"});

            assertThat(result).containsExactly("seasonal");
        }

        @Test
        void firstArg_filters() {
            ArrayList<String> result = huntCommand.tabComplete(consoleSender, new String[]{"hunt", "cr"});

            assertThat(result).containsExactly("create");
        }

        @Test
        void deleteSecondArg_returnsHuntNamesExceptDefault() {
            when(huntService.getHuntNames()).thenReturn(java.util.List.of("default", "myhunt", "other"));

            ArrayList<String> result = huntCommand.tabComplete(consoleSender, new String[]{"hunt", "delete", ""});

            assertThat(result).contains("myhunt", "other")
                    .doesNotContain("default");
        }

        @Test
        void enableSecondArg_returnsAllHuntNames() {
            when(huntService.getHuntNames()).thenReturn(java.util.List.of("default", "myhunt"));

            ArrayList<String> result = huntCommand.tabComplete(consoleSender, new String[]{"hunt", "enable", ""});

            assertThat(result).contains("default", "myhunt");
        }

        @Test
        void transferSecondArg_returnsHeadNames() {
            when(headService.getHeadRawNameOrUuid()).thenReturn(new ArrayList<>(java.util.List.of("head1", "head2")));

            ArrayList<String> result = huntCommand.tabComplete(consoleSender, new String[]{"hunt", "transfer", ""});

            assertThat(result).contains("head1", "head2");
        }

        @Test
        void assignThirdArg_returnsModes() {
            ArrayList<String> result = huntCommand.tabComplete(consoleSender, new String[]{"hunt", "assign", "myhunt", ""});

            assertThat(result).contains("all", "radius");
        }

        @Test
        void transferThirdArg_returnsHuntNames() {
            when(huntService.getHuntNames()).thenReturn(java.util.List.of("default", "myhunt"));

            ArrayList<String> result = huntCommand.tabComplete(consoleSender, new String[]{"hunt", "transfer", "headuuid", ""});

            assertThat(result).contains("default", "myhunt");
        }

        @Test
        void deleteFourthArg_returnsFlags() {
            ArrayList<String> result = huntCommand.tabComplete(consoleSender, new String[]{"hunt", "delete", "myhunt", ""});

            assertThat(result).contains("--confirm", "--keepHeads");
        }

        @Test
        void deleteFallbackAfterKeepHeads_showsFallbackFlag() {
            ArrayList<String> result = huntCommand.tabComplete(consoleSender, new String[]{"hunt", "delete", "myhunt", "--keepheads", ""});

            assertThat(result).contains("--fallback");
        }

        @Test
        void deleteAfterFallback_returnsHuntNames() {
            when(huntService.getHuntNames()).thenReturn(java.util.List.of("default", "myhunt", "other"));

            ArrayList<String> result = huntCommand.tabComplete(consoleSender, new String[]{"hunt", "delete", "myhunt", "--keepheads", "--fallback", ""});

            assertThat(result).contains("default", "other")
                    .doesNotContain("myhunt");
        }

        @Test
        void unknownLength_returnsEmpty() {
            ArrayList<String> result = huntCommand.tabComplete(consoleSender, new String[]{"hunt", "list", "extra", "args", "here"});

            assertThat(result).isEmpty();
        }
    }
}
