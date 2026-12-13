package fr.aerwyn81.headblocks.utils.config;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class LegacySpinMigrationTest {

    @TempDir
    Path tempDir;

    private File config(String yaml) throws IOException {
        var file = tempDir.resolve("config.yml").toFile();
        Files.writeString(file.toPath(), yaml);
        return file;
    }

    private File hunts() {
        return tempDir.resolve("hunts").toFile();
    }

    private File hunt(String id, String extra) throws IOException {
        hunts().mkdirs();
        var file = new File(hunts(), id + ".yml");
        Files.writeString(file.toPath(), "id: " + id + "\n" + extra);
        return file;
    }

    private YamlConfiguration read(File file) {
        return YamlConfiguration.loadConfiguration(file);
    }

    @Test
    void enabledGlobally_turnsItOnInEveryHuntWithoutItsOwnValue() throws IOException {
        var plain = hunt("plain", "");
        var off = hunt("off", "config:\n  spin:\n    enabled: false\n");
        var file = config("spin:\n  enabled: true\n  speed: 20\n  linked: true\n");

        int migrated = LegacySpinMigration.migrate(file, hunts());

        assertThat(migrated).isEqualTo(1);
        assertThat(read(plain).getBoolean("config.spin.enabled")).isTrue();
        assertThat(read(plain).contains("config.spin.speed")).isFalse();
        assertThat(read(off).getBoolean("config.spin.enabled")).isFalse();
    }

    @Test
    void unreadableHuntFile_isLeftAsItIs() throws IOException {
        var broken = hunt("broken", "behaviors:\n\tfree: {}\nlocations: [oops\n");
        var before = Files.readString(broken.toPath());

        LegacySpinMigration.migrate(config("spin:\n  enabled: true\n"), hunts());

        assertThat(Files.readString(broken.toPath())).isEqualTo(before);
    }

    @Test
    void customSpeedAndLinked_areCarriedToo() throws IOException {
        var plain = hunt("plain", "config:\n  spin:\n    enabled: true\n");
        var file = config("spin:\n  enabled: false\n  speed: 40\n  linked: false\n");

        LegacySpinMigration.migrate(file, hunts());

        var yaml = read(plain);
        assertThat(yaml.getBoolean("config.spin.enabled")).isTrue();
        assertThat(yaml.getInt("config.spin.speed")).isEqualTo(40);
        assertThat(yaml.getBoolean("config.spin.linked")).isFalse();
    }

    @Test
    void defaultValues_touchNothing() throws IOException {
        var plain = hunt("plain", "");
        var before = Files.readString(plain.toPath());
        var file = config("spin:\n  enabled: false\n  speed: 20\n  linked: true\n");

        assertThat(LegacySpinMigration.migrate(file, hunts())).isZero();
        assertThat(Files.readString(plain.toPath())).isEqualTo(before);
    }

    @Test
    void noSpinSection_touchesNothing() throws IOException {
        hunt("plain", "");

        assertThat(LegacySpinMigration.migrate(config("language: en\n"), hunts())).isZero();
        assertThat(LegacySpinMigration.migrate(tempDir.resolve("missing.yml").toFile(), hunts())).isZero();
    }

    @Test
    void missingEnabledKey_keepsTheFormerDefaultOfTheCode() throws IOException {
        var plain = hunt("plain", "");

        LegacySpinMigration.migrate(config("spin:\n  speed: 20\n"), hunts());

        assertThat(read(plain).getBoolean("config.spin.enabled")).isTrue();
    }

    @Test
    void noHuntYet_preparesTheDefaultHunt() throws IOException {
        LegacySpinMigration.migrate(config("spin:\n  enabled: true\n"), hunts());

        var yaml = read(new File(hunts(), "default.yml"));
        assertThat(yaml.getBoolean("config.spin.enabled")).isTrue();
        assertThat(yaml.contains("id")).isFalse();
    }

    @Test
    void runningTwice_changesNothingMore() throws IOException {
        var plain = hunt("plain", "");
        var file = config("spin:\n  enabled: true\n");
        LegacySpinMigration.migrate(file, hunts());
        var once = Files.readString(plain.toPath());

        assertThat(LegacySpinMigration.migrate(file, hunts())).isZero();
        assertThat(Files.readString(plain.toPath())).isEqualTo(once);
    }
}
