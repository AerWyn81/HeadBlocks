package fr.aerwyn81.headblocks.data;

import com.cryptomorin.xseries.XSound;
import fr.aerwyn81.headblocks.utils.internal.LogUtil;
import fr.aerwyn81.headblocks.utils.scheduler.SchedulerAdapter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

public record Melody(List<Note> notes) {

    public static final Melody EMPTY = new Melody(List.of());

    private static final float MIN_PITCH = 0.5f;
    private static final float MAX_PITCH = 2.0f;
    private static final java.util.regex.Pattern SOUND_KEY = java.util.regex.Pattern.compile("([a-z0-9_.-]+:)?[a-z0-9_./-]+");

    public record Note(XSound sound, String key, float pitch, long tick) {
        public Note(XSound sound, float pitch, long tick) {
            this(sound, null, pitch, tick);
        }
    }

    public Melody {
        notes = List.copyOf(notes);
    }

    public Melody withSpeed(double speed) {
        if (speed <= 0 || speed == 1) {
            return this;
        }
        return new Melody(notes.stream()
                .map(note -> new Note(note.sound(), note.key(), note.pitch(), Math.round(note.tick() / speed)))
                .toList());
    }

    public boolean isEmpty() {
        return notes.isEmpty();
    }

    public List<String> toEntries() {
        return notes.stream()
                .map(note -> (note.sound() != null ? note.sound().name() : note.key()) + ":" + note.pitch() + ":" + note.tick())
                .toList();
    }

    public static Melody parse(List<String> entries) {
        if (entries == null || entries.isEmpty()) {
            return EMPTY;
        }

        var notes = new ArrayList<Note>();
        for (String entry : entries) {
            var note = parseNote(entry);
            if (note == null) {
                LogUtil.warning("Melody note \"{0}\" is invalid, expected SOUND:pitch:tick (e.g. BLOCK_NOTE_BLOCK_BELL:1.0:4). It was skipped.", entry);
            } else {
                notes.add(note);
            }
        }
        return new Melody(notes);
    }

    static Note parseNote(String entry) {
        if (entry == null || entry.isBlank()) {
            return null;
        }

        var parts = new ArrayList<>(List.of(entry.trim().split(":")));
        var numbers = new ArrayList<String>();
        while (numbers.size() < 2 && parts.size() > 1 && isNumber(parts.get(parts.size() - 1).trim())) {
            numbers.add(0, parts.remove(parts.size() - 1).trim());
        }

        var name = String.join(":", parts).trim();
        var sound = XSound.of(name);
        var key = name.toLowerCase(java.util.Locale.ROOT);
        if (sound.isEmpty() && (!key.contains(".") || !SOUND_KEY.matcher(key).matches())) {
            return null;
        }

        float pitch = numbers.isEmpty() ? 1f : Float.parseFloat(numbers.get(0));
        long tick = numbers.size() > 1 ? (long) Double.parseDouble(numbers.get(1)) : 0L;
        if (tick < 0 || Float.isNaN(pitch) || numbers.size() > 1 && numbers.get(1).contains(".")) {
            return null;
        }

        float clamped = Math.max(MIN_PITCH, Math.min(MAX_PITCH, pitch));
        return sound.map(xSound -> new Note(xSound, null, clamped, tick))
                .orElseGet(() -> new Note(null, key, clamped, tick));
    }

    private static boolean isNumber(String value) {
        try {
            Float.parseFloat(value);
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    public void play(Player player, SchedulerAdapter scheduler) {
        for (var note : notes) {
            if (note.tick() == 0) {
                playNote(player, note);
            } else {
                scheduler.runTaskLater(player, () -> playNote(player, note), note.tick());
            }
        }
    }

    private static void playNote(Player player, Note note) {
        if (!player.isOnline()) {
            return;
        }

        if (note.sound() == null) {
            player.playSound(player.getLocation(), note.key(), 1f, note.pitch());
            return;
        }

        note.sound().record()
                .withPitch(note.pitch())
                .soundPlayer()
                .forPlayers(player)
                .atLocation(player.getLocation())
                .play();
    }
}
