package fr.aerwyn81.headblocks.services;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

import static org.assertj.core.api.Assertions.assertThat;

class LanguageFilesTest {

    private static Set<String> keysOf(String file) throws Exception {
        try (var stream = Objects.requireNonNull(LanguageFilesTest.class.getResourceAsStream("/language/" + file));
             var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            var yaml = new YamlConfiguration();
            yaml.load(reader);
            var keys = new TreeSet<String>();
            yaml.getKeys(true).stream().filter(key -> !yaml.isConfigurationSection(key)).forEach(keys::add);
            return keys;
        }
    }

    @Test
    void everyKey_existsInBothLanguages() throws Exception {
        assertThat(keysOf("messages_fr.yml")).containsExactlyElementsOf(keysOf("messages_en.yml"));
    }

    @Test
    void everyHuntSettingOfTheEditMenus_hasItsTexts() throws Exception {
        var keys = keysOf("messages_en.yml");
        for (var page : fr.aerwyn81.headblocks.services.gui.types.settings.HuntSettingsPage.values()) {
            assertThat(keys).contains(page.titleKey(), page.nameKey(), page.loreKey());
            for (var group : page.groups()) {
                assertThat(keys).contains(group.nameKey(), group.loreKey());
            }
            for (var entry : page.entries()) {
                assertThat(keys).contains(entry.nameKey(), entry.loreKey());
                if (entry.lockedKey() != null) {
                    assertThat(keys).contains(entry.lockedKey());
                }
            }
        }
    }
}
