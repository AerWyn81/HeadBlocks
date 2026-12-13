package fr.aerwyn81.headblocks.utils.config;

import fr.aerwyn81.headblocks.utils.internal.LogUtil;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;

public final class YamlFiles {

    private YamlFiles() {
    }

    public static YamlConfiguration loadOrNull(File file) {
        var yaml = new YamlConfiguration();
        try {
            yaml.load(file);
            return yaml;
        } catch (IOException | InvalidConfigurationException e) {
            LogUtil.error("Cannot read {0}, it was left untouched: {1}", file.getName(), e.getMessage());
            return null;
        }
    }
}
