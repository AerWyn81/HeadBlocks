package fr.aerwyn81.headblocks.services.gui.types;

import fr.aerwyn81.headblocks.ServiceRegistry;
import fr.aerwyn81.headblocks.data.hunt.HBHunt;
import fr.aerwyn81.headblocks.data.hunt.HuntState;
import fr.aerwyn81.headblocks.services.*;
import fr.aerwyn81.headblocks.utils.internal.InternalException;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class HuntEditGuiTest {

    @Mock
    private ServiceRegistry registry;
    @Mock
    private HuntService huntService;
    @Mock
    private HuntConfigService huntConfigService;
    @Mock
    private StorageService storageService;
    @Mock
    private LanguageService languageService;
    @Mock
    private ConfigService configService;
    @Mock
    private AreaEnforcementService areaEnforcementService;
    @Mock
    private SpawnService spawnService;
    @Mock
    private Player player;

    private HuntEditGui gui;
    private HBHunt hunt;

    @BeforeEach
    void setUp() {
        lenient().when(registry.getHuntService()).thenReturn(huntService);
        lenient().when(registry.getHuntConfigService()).thenReturn(huntConfigService);
        lenient().when(registry.getStorageService()).thenReturn(storageService);
        lenient().when(registry.getLanguageService()).thenReturn(languageService);
        lenient().when(languageService.message(anyString())).thenReturn("msg");
        lenient().when(registry.getAreaEnforcementService()).thenReturn(areaEnforcementService);
        lenient().when(registry.getSpawnService()).thenReturn(spawnService);

        hunt = new HBHunt(configService, "easter", "Easter", HuntState.ACTIVE, 1, "EGG");
        gui = spy(new HuntEditGui(registry));
        lenient().doNothing().when(gui).open(any(), anyString());
    }

    @Test
    void applyIdentity_savesTheNewValuesAndRenamesInTheDatabase() throws InternalException {
        when(huntService.getHuntById("easter")).thenReturn(hunt);

        var saved = gui.applyIdentity(player, "easter", new HuntIdentityGui.Identity("&6Easter 2027", "GOLD_BLOCK", 5, HuntState.ACTIVE));

        assertThat(hunt.getDisplayName()).isEqualTo("&6Easter 2027");
        assertThat(hunt.getIcon()).isEqualTo("GOLD_BLOCK");
        assertThat(hunt.getPriority()).isEqualTo(5);
        verify(huntConfigService).saveHunt(hunt);
        verify(storageService).updateHuntNameInDb("easter", "&6Easter 2027");
        verify(storageService).incrementHuntVersion();
        verify(huntService, never()).switchState(any(), any());
        assertThat(saved).isSameAs(hunt);
    }

    @Test
    void applyIdentity_sameName_doesNotTouchTheDatabaseName() throws InternalException {
        when(huntService.getHuntById("easter")).thenReturn(hunt);

        gui.applyIdentity(player, "easter", new HuntIdentityGui.Identity("Easter", "EGG", 2, HuntState.ACTIVE));

        verify(storageService, never()).updateHuntNameInDb(anyString(), anyString());
        assertThat(hunt.getPriority()).isEqualTo(2);
    }

    @Test
    void applyIdentity_stateChange_goesThroughTheSharedStateSwitch() throws InternalException {
        when(huntService.getHuntById("easter")).thenReturn(hunt);

        gui.applyIdentity(player, "easter", new HuntIdentityGui.Identity("Easter", "EGG", 1, HuntState.INACTIVE));

        verify(huntService).switchState(hunt, HuntState.INACTIVE);
    }

    @Test
    void applyIdentity_deletedHunt_isRefused() {
        when(huntService.getHuntById("easter")).thenReturn(null);

        gui.applyIdentity(player, "easter", new HuntIdentityGui.Identity("New", "EGG", 1, HuntState.ACTIVE));

        verify(languageService).message("Messages.HuntEditGone");
        verify(player).closeInventory();
        verifyNoInteractions(huntConfigService);
        assertThat(hunt.getDisplayName()).isEqualTo("Easter");
    }

    @Test
    void applyIdentity_storageError_warnsThePlayer() throws InternalException {
        when(huntService.getHuntById("easter")).thenReturn(hunt);
        doThrow(new InternalException("db down")).when(storageService).updateHuntNameInDb("easter", "New");

        gui.applyIdentity(player, "easter", new HuntIdentityGui.Identity("New", "EGG", 1, HuntState.ACTIVE));

        verify(languageService).message("Messages.StorageError");
    }

    @Test
    void identity_priorityNeverGoesBelowZero() {
        var identity = new HuntIdentityGui.Identity("Easter", "EGG", 3, HuntState.ACTIVE);

        assertThat(identity.withPriority(-7).priority()).isZero();
    }

    @Test
    void identity_toggled_switchesBetweenActiveAndInactive() {
        var identity = new HuntIdentityGui.Identity("Easter", "EGG", 1, HuntState.ACTIVE);

        assertThat(identity.toggled().state()).isEqualTo(HuntState.INACTIVE);
        assertThat(identity.toggled().toggled().state()).isEqualTo(HuntState.ACTIVE);
    }

    @Test
    void applyRequirements_savesTheNewSet() {
        when(huntService.getHuntById("easter")).thenReturn(hunt);
        var requirements = mock(fr.aerwyn81.headblocks.data.hunt.requirement.RequirementSet.class);

        gui.applyRequirements(player, "easter", requirements);

        assertThat(hunt.getRequirements()).isSameAs(requirements);
        verify(huntConfigService).saveHunt(hunt);
        verify(storageService).incrementHuntVersion();
        verify(areaEnforcementService).sanitizeArea(hunt);
        verify(languageService, never()).message("Messages.HuntEditAreaDisabled");
        verify(spawnService, never()).reconfigure(any());
    }

    @Test
    void applyRequirements_withAnAreaLeavingHeadsOutside_warnsTheAdmin() {
        when(huntService.getHuntById("easter")).thenReturn(hunt);
        when(areaEnforcementService.sanitizeArea(hunt)).thenReturn("2 head(s) outside the area");

        gui.applyRequirements(player, "easter", null);

        verify(languageService).message("Messages.HuntEditAreaDisabled");
    }

    @Test
    void applyRequirements_ofASpawnInAreaHunt_replacesTheHeads() {
        when(huntService.getHuntById("easter")).thenReturn(hunt);
        var spawn = mock(fr.aerwyn81.headblocks.data.hunt.behavior.SpawnBehavior.class);
        when(spawn.placement()).thenReturn(fr.aerwyn81.headblocks.data.hunt.behavior.SpawnBehavior.Placement.AREA);
        hunt.setBehaviors(java.util.List.of(spawn));

        gui.applyRequirements(player, "easter", null);

        verify(spawnService).reconfigure(hunt);
    }

    @Test
    void applyRequirements_deletedHunt_isRefused() {
        when(huntService.getHuntById("easter")).thenReturn(null);

        gui.applyRequirements(player, "easter", null);

        verify(languageService).message("Messages.HuntEditGone");
        verifyNoInteractions(huntConfigService);
    }
}
