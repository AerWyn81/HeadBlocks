package fr.aerwyn81.headblocks.data;

import com.cryptomorin.xseries.XSound;
import fr.aerwyn81.headblocks.utils.scheduler.SchedulerAdapter;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class MelodyTest {

    @Test
    void parseNote_readsSoundPitchAndTick() {
        var note = Melody.parseNote("BLOCK_NOTE_BLOCK_BELL:1.5:8");

        assertThat(note).isNotNull();
        assertThat(note.sound()).isEqualTo(XSound.BLOCK_NOTE_BLOCK_BELL);
        assertThat(note.pitch()).isEqualTo(1.5f);
        assertThat(note.tick()).isEqualTo(8);
    }

    @Test
    void parseNote_defaultsPitchAndTick() {
        var note = Melody.parseNote("block_note_block_bell");

        assertThat(note).isNotNull();
        assertThat(note.pitch()).isEqualTo(1f);
        assertThat(note.tick()).isZero();
    }

    @Test
    void parseNote_clampsThePitch() {
        assertThat(Melody.parseNote("BLOCK_NOTE_BLOCK_BELL:0.1:0").pitch()).isEqualTo(0.5f);
        assertThat(Melody.parseNote("BLOCK_NOTE_BLOCK_BELL:9:0").pitch()).isEqualTo(2f);
    }

    @Test
    void parseNote_rejectsInvalidEntries() {
        assertThat(Melody.parseNote(null)).isNull();
        assertThat(Melody.parseNote(" ")).isNull();
        assertThat(Melody.parseNote("NOT_A_SOUND:1:0")).isNull();
        assertThat(Melody.parseNote("BLOCK_NOTE_BLOCK_BELL:high:0")).isNull();
        assertThat(Melody.parseNote("BLOCK_NOTE_BLOCK_BELL:1:-2")).isNull();
        assertThat(Melody.parseNote("BLOCK_NOTE_BLOCK_BELL:NaN:0")).isNull();
        assertThat(Melody.parseNote("BLOCK_NOTE_BLOCK_BELL:1:0:4")).isNull();
    }

    @Test
    void parse_skipsInvalidNotes() {
        var melody = Melody.parse(List.of("BLOCK_NOTE_BLOCK_BELL:1:0", "oops", "BLOCK_NOTE_BLOCK_CHIME:2:4"));

        assertThat(melody.notes()).hasSize(2);
    }

    @Test
    void parse_emptyOrNull_isEmpty() {
        assertThat(Melody.parse(null).isEmpty()).isTrue();
        assertThat(Melody.parse(List.of()).isEmpty()).isTrue();
    }

    @Test
    void play_schedulesTheLaterNotesAtTheirTick() {
        var melody = Melody.parse(List.of("BLOCK_NOTE_BLOCK_BELL:1:0", "BLOCK_NOTE_BLOCK_BELL:1:6", "BLOCK_NOTE_BLOCK_BELL:1:12"));
        Player player = mock(Player.class);
        SchedulerAdapter scheduler = mock(SchedulerAdapter.class);

        melody.play(player, scheduler);

        verify(scheduler).runTaskLater(eq(player), any(Runnable.class), eq(6L));
        verify(scheduler).runTaskLater(eq(player), any(Runnable.class), eq(12L));
        verify(scheduler, times(2)).runTaskLater(any(org.bukkit.entity.Entity.class), any(Runnable.class), anyLong());
    }

    @Test
    void play_skipsAPlayerWhoLeft() {
        var melody = Melody.parse(List.of("BLOCK_NOTE_BLOCK_BELL:1:0"));
        Player player = mock(Player.class);
        when(player.isOnline()).thenReturn(false);

        melody.play(player, mock(SchedulerAdapter.class));

        verify(player, never()).getLocation();
    }

    @Test
    void withSpeed_scalesTheTicksOnly() {
        var melody = Melody.parse(List.of("BLOCK_NOTE_BLOCK_BELL:1.5:0", "BLOCK_NOTE_BLOCK_BELL:1:6", "BLOCK_NOTE_BLOCK_BELL:1:9"));

        var slower = melody.withSpeed(0.5);
        var faster = melody.withSpeed(2);

        assertThat(slower.notes()).extracting(Melody.Note::tick).containsExactly(0L, 12L, 18L);
        assertThat(faster.notes()).extracting(Melody.Note::tick).containsExactly(0L, 3L, 5L);
        assertThat(slower.notes().getFirst().pitch()).isEqualTo(1.5f);
    }

    @Test
    void withSpeed_normalOrInvalid_keepsTheMelody() {
        var melody = Melody.parse(List.of("BLOCK_NOTE_BLOCK_BELL:1:6"));

        assertThat(melody.withSpeed(1)).isSameAs(melody);
        assertThat(melody.withSpeed(0)).isSameAs(melody);
        assertThat(melody.withSpeed(-2)).isSameAs(melody);
    }

    @Test
    void parseNote_customSound_keepsItsKey() {
        var note = Melody.parseNote("myserver:jingle.bell:1.2:4");

        assertThat(note.sound()).isNull();
        assertThat(note.key()).isEqualTo("myserver:jingle.bell");
        assertThat(note.pitch()).isEqualTo(1.2f);
        assertThat(note.tick()).isEqualTo(4L);
    }

    @Test
    void parseNote_namespacedVanillaSound_withoutNumbers() {
        var note = Melody.parseNote("minecraft:block.note_block.bell");

        assertThat(note).isNotNull();
        assertThat(note.pitch()).isEqualTo(1f);
        assertThat(note.tick()).isZero();
    }

    @Test
    void parseNote_decimalTick_isRejected() {
        assertThat(Melody.parseNote("BLOCK_NOTE_BLOCK_BELL:1:1.5")).isNull();
    }

    @Test
    void play_customSound_isPlayedByItsKey() {
        var melody = Melody.parse(List.of("myserver:jingle.bell:1.5:0"));
        Player player = mock(Player.class);
        when(player.isOnline()).thenReturn(true);
        var location = mock(org.bukkit.Location.class);
        when(player.getLocation()).thenReturn(location);

        melody.play(player, mock(SchedulerAdapter.class));

        verify(player).playSound(location, "myserver:jingle.bell", 1f, 1.5f);
    }

    @Test
    void withSpeed_keepsTheCustomKey() {
        var faster = Melody.parse(List.of("myserver:jingle.bell:1:8")).withSpeed(2);

        assertThat(faster.notes()).singleElement().satisfies(note -> {
            assertThat(note.key()).isEqualTo("myserver:jingle.bell");
            assertThat(note.tick()).isEqualTo(4L);
        });
    }

    @Test
    void customSound_withCharactersMinecraftRefuses_isSkipped() {
        assertThat(Melody.parseNote("BLOCK_NOTE_BLOCK_BELL;1.0;4")).isNull();
        assertThat(Melody.parseNote("my sound.ding:1:0")).isNull();
        assertThat(Melody.parseNote("myserver:custom.ding:1.2:4")).isNotNull();
    }

    @Test
    void toEntries_readBackGiveTheSameMelody() {
        var melody = Melody.parse(List.of("BLOCK_NOTE_BLOCK_BELL:1.5:0", "custom.pack:chime:0.5:8"));

        assertThat(Melody.parse(melody.toEntries())).isEqualTo(melody);
    }
}
