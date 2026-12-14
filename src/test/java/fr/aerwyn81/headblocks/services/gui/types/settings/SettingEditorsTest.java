package fr.aerwyn81.headblocks.services.gui.types.settings;

import fr.aerwyn81.headblocks.ServiceRegistry;
import fr.aerwyn81.headblocks.data.HintMode;
import fr.aerwyn81.headblocks.services.ChatPromptService;
import fr.aerwyn81.headblocks.services.LanguageService;
import org.bukkit.Color;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SettingEditorsTest {

    @Mock
    private ServiceRegistry registry;
    @Mock
    private LanguageService languageService;
    @Mock
    private ChatPromptService chatPromptService;
    @Mock
    private Player player;

    private final AtomicReference<Object> applied = new AtomicReference<>();
    private Runnable reopen;

    @BeforeEach
    void setUp() {
        lenient().when(registry.getLanguageService()).thenReturn(languageService);
        lenient().when(registry.getChatPromptService()).thenReturn(chatPromptService);
        lenient().when(languageService.message(anyString())).thenReturn("msg");
        reopen = mock(Runnable.class);
    }

    private <T> SettingClick<T> click(ClickType type, T current) {
        return new SettingClick<>(registry, player, "easter", false, type, current, applied::set,
                applied::set, reopen);
    }

    @SuppressWarnings("unchecked")
    private void typeInChat(String input) {
        var onInput = ArgumentCaptor.forClass(Consumer.class);
        verify(chatPromptService).prompt(eq(player), anyString(), onInput.capture(), any());
        onInput.getValue().accept(input);
    }

    @Test
    void toggle_flipsTheValue() {
        SettingEditors.toggle().onClick(click(ClickType.LEFT, true));

        assertThat(applied.get()).isEqualTo(false);
    }

    @Test
    void integer_stepsAndStaysInItsBounds() {
        var editor = SettingEditors.integer(1, 10, 0, 20);

        editor.onClick(click(ClickType.SHIFT_LEFT, 15));
        assertThat(applied.get()).isEqualTo(20);

        editor.onClick(click(ClickType.RIGHT, 0));
        assertThat(applied.get()).isEqualTo(0);

        editor.onClick(click(ClickType.LEFT, 4));
        assertThat(applied.get()).isEqualTo(5);
    }

    @Test
    void decimal_roundsToTwoDecimals() {
        SettingEditors.decimal(0.1, 0.5, 0, 5).onClick(click(ClickType.LEFT, 0.2));

        assertThat(applied.get()).isEqualTo(0.3);
    }

    @Test
    void lines_addALineTypedInTheChat() {
        SettingEditors.lines().onClick(click(ClickType.LEFT, List.of("first")));

        typeInChat("second");

        assertThat(applied.get()).isEqualTo(List.of("first", "second"));
    }

    @Test
    void lines_rightClickRemovesTheLastLine_andShiftLeftEmptiesTheList() {
        var editor = SettingEditors.lines();

        editor.onClick(click(ClickType.RIGHT, List.of("first", "second")));
        assertThat(applied.get()).isEqualTo(List.of("first"));

        editor.onClick(click(ClickType.SHIFT_LEFT, List.of("first")));
        assertThat(applied.get()).isEqualTo(new ArrayList<>());
    }

    @Test
    void choice_cyclesThroughTheValues() {
        var editor = SettingEditors.choice(HintMode.values());

        editor.onClick(click(ClickType.LEFT, null));
        assertThat(applied.get()).isEqualTo(HintMode.values()[0]);

        editor.onClick(click(ClickType.LEFT, HintMode.values()[HintMode.values().length - 1]));
        assertThat(applied.get()).isEqualTo(HintMode.values()[0]);
    }

    @Test
    void parsed_invalidInput_keepsTheValueAndReopens() {
        SettingEditors.parsed(HuntSettingsPage::colors, HuntSettingsPage::colorsText)
                .onClick(click(ClickType.LEFT, List.of()));

        typeInChat("red");

        assertThat(applied.get()).isNull();
        verify(languageService).message("Gui.SettingInvalid");
        verify(reopen).run();
    }

    @Test
    void colors_parseAndPrintRgbTriples() {
        var colors = HuntSettingsPage.colors("255,0,0  0,128,255");

        assertThat(colors).containsExactly(Color.fromRGB(255, 0, 0), Color.fromRGB(0, 128, 255));
        assert colors != null;
        assertThat(HuntSettingsPage.colorsText(colors)).isEqualTo("255,0,0 0,128,255");
        assertThat(HuntSettingsPage.colors("300,0,0")).isNull();
    }

    @Test
    void anEmptyTier_givesNoReward() {
        assertThat(SettingEditors.rewards(new fr.aerwyn81.headblocks.data.TieredReward(5, List.of(), List.of(), List.of(), -1, true))).isFalse();
        assertThat(SettingEditors.rewards(new fr.aerwyn81.headblocks.data.TieredReward(5, List.of(), List.of("say hi"), List.of(), -1, false))).isTrue();
    }

    @Test
    void particleName_refusesAnUnknownParticleWithoutThrowing() {
        assertThat(SettingEditors.particleName("not_a_particle")).isNull();
        assertThat(SettingEditors.particleName("flame")).isEqualTo("FLAME");
    }
}
