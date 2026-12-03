package fr.aerwyn81.headblocks.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class HuntFileWriterTest {

    @TempDir
    Path dir;

    private HuntFileWriter writerIn(Path folder) {
        return new HuntFileWriter(huntId -> new File(folder.toFile(), huntId + ".yml"));
    }

    @Test
    void write_savesTheContentAndClearsTheUnsavedChanges() throws IOException {
        var writer = writerIn(dir);
        var revision = writer.markChanged("hunt");
        assertThat(writer.hasUnsavedChanges("hunt")).isTrue();

        writer.write("hunt", "id: hunt", revision);

        assertThat(Files.readString(dir.resolve("hunt.yml"))).isEqualTo("id: hunt");
        assertThat(writer.hasUnsavedChanges("hunt")).isFalse();
    }

    @Test
    void write_olderRevision_neverOverwritesANewerOne() throws IOException {
        var writer = writerIn(dir);
        var older = writer.markChanged("hunt");
        var newer = writer.markChanged("hunt");

        writer.write("hunt", "newer", newer);
        writer.write("hunt", "older", older);

        assertThat(Files.readString(dir.resolve("hunt.yml"))).isEqualTo("newer");
    }

    @Test
    void write_failure_keepsTheChangesUnsaved() {
        var writer = writerIn(dir.resolve("missing-folder"));
        var revision = writer.markChanged("hunt");

        writer.write("hunt", "content", revision);

        assertThat(writer.hasUnsavedChanges("hunt")).isTrue();
    }

    @Test
    void write_fileBrieflyHeldOpen_isSavedOnceReleased() throws Exception {
        var writer = writerIn(dir);
        var file = dir.resolve("hunt.yml");
        Files.writeString(file, "old");
        var revision = writer.markChanged("hunt");

        var reader = new FileInputStream(file.toFile());
        var release = new Thread(() -> {
            try {
                Thread.sleep(30);
                reader.close();
            } catch (Exception ignored) {
                // ignored: the test only needs the file released
            }
        });
        release.start();

        writer.write("hunt", "new", revision);
        release.join();

        assertThat(Files.readString(file)).isEqualTo("new");
        assertThat(writer.hasUnsavedChanges("hunt")).isFalse();
    }

    @Test
    void untouchedHunt_hasNoUnsavedChanges() {
        assertThat(writerIn(dir).hasUnsavedChanges("hunt")).isFalse();
    }

    @Test
    void forget_dropsTheRevisionsOfADeletedHunt() {
        var writer = writerIn(dir);
        writer.markChanged("hunt");

        writer.forget("hunt");

        assertThat(writer.hasUnsavedChanges("hunt")).isFalse();
        assertThat(writer.revisionOf("hunt")).isZero();
    }
}
