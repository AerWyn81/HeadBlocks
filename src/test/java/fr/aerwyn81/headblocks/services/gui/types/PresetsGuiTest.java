package fr.aerwyn81.headblocks.services.gui.types;

import fr.aerwyn81.headblocks.ServiceRegistry;
import fr.aerwyn81.headblocks.data.hunt.HuntPreset;
import fr.aerwyn81.headblocks.services.LanguageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PresetsGuiTest {

    @Mock
    private ServiceRegistry registry;

    @Mock
    private LanguageService languageService;

    private PresetsGui gui;

    @BeforeEach
    void setUp() {
        when(registry.getLanguageService()).thenReturn(languageService);
        when(languageService.message("Gui.PresetBehaviors")).thenReturn("Behaviors: %behaviors%");
        lenient().when(languageService.message("Gui.PresetNoBehavior")).thenReturn("heads to find");
        lenient().when(languageService.message("Gui.BehaviorScheduledName")).thenReturn("Scheduled");
        lenient().when(languageService.message("Gui.BehaviorSpawnName")).thenReturn("Spawning heads");
        when(languageService.messageList("Gui.PresetLore")).thenReturn(List.of("", "Click"));
        gui = new PresetsGui(registry);
    }

    @Test
    void lore_showsAHeadlineBulletsAndTheBehaviors() {
        var christmas = new HuntPreset("christmas", "Christmas", "PAPER",
                List.of("Gifts", "Per player", "Revealed up close"), List.of("scheduled", "spawn"));

        assertThat(gui.loreOf(christmas)).containsExactly(
                "", "§fGifts", "§8• §7Per player", "§8• §7Revealed up close",
                "", "Behaviors: Scheduled§7, Spawning heads",
                "", "Click");
    }

    @Test
    void lore_ofAPresetWithoutBehavior_saysHeadsToFind() {
        var lobby = new HuntPreset("lobby", "Lobby", "PAPER", List.of(), List.of());

        assertThat(gui.loreOf(lobby)).containsExactly("", "", "Behaviors: heads to find", "", "Click");
    }
}
