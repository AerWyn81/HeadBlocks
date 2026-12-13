package fr.aerwyn81.headblocks.services;

import fr.aerwyn81.headblocks.data.hunt.HuntPreset;
import fr.aerwyn81.headblocks.utils.bukkit.PluginProvider;
import fr.aerwyn81.headblocks.utils.internal.LogUtil;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

public class HuntPresets {
    static final List<String> BUNDLED = List.of("lobby", "trail", "speedrun", "easter", "halloween", "christmas");
    private static final String PRESET_KEY = "preset";

    private static final String EXTENSION = ".yml";
    private static final List<String> HUNT_KEYS = List.of("id", "displayName", "state", "locations");

    private final PluginProvider pluginProvider;
    private final File directory;

    public HuntPresets(PluginProvider pluginProvider) {
        this.pluginProvider = pluginProvider;
        this.directory = new File(pluginProvider.getDataFolder(), "presets");
    }

    public void install() {
        if (!directory.exists() && !directory.mkdirs()) {
            LogUtil.error("Failed to create presets directory: {0}", directory.getAbsolutePath());
            return;
        }

        for (String name : BUNDLED) {
            var target = new File(directory, name + EXTENSION);
            if (target.exists()) {
                continue;
            }

            try (var input = pluginProvider.getResource("presets/" + name + EXTENSION)) {
                if (input == null) {
                    LogUtil.error("Bundled preset {0} is missing from the plugin jar.", name);
                    continue;
                }
                Files.copy(input, target.toPath());
            } catch (IOException e) {
                LogUtil.error("Failed to install preset {0}: {1}", name, e.getMessage());
            }
        }
    }

    public List<String> names() {
        var files = directory.listFiles((dir, name) -> name.endsWith(EXTENSION));
        if (files == null) {
            return List.of();
        }

        return Arrays.stream(files)
                .map(file -> file.getName().substring(0, file.getName().length() - EXTENSION.length()))
                .filter(HuntPresets::isValidName)
                .sorted()
                .toList();
    }

    public YamlConfiguration load(String name) {
        if (name == null || !isValidName(name)) {
            return null;
        }

        var file = new File(directory, name + EXTENSION);
        if (!file.isFile()) {
            return null;
        }

        var yaml = YamlConfiguration.loadConfiguration(file);
        HUNT_KEYS.forEach(key -> yaml.set(key, null));
        return yaml;
    }

    public YamlConfiguration hunt(String name) {
        var yaml = load(name);
        if (yaml != null) {
            yaml.set(PRESET_KEY, null);
        }
        return yaml;
    }

    public List<HuntPreset> all() {
        return names().stream()
                .map(this::find)
                .filter(Objects::nonNull)
                .toList();
    }

    public HuntPreset find(String name) {
        var yaml = load(name);
        if (yaml == null) {
            return null;
        }

        var configuredName = yaml.getString(PRESET_KEY + ".name");
        var displayName = configuredName != null && !configuredName.isBlank()
                ? configuredName
                : Character.toUpperCase(name.charAt(0)) + name.substring(1);

        var section = yaml.getConfigurationSection("behaviors");
        var behaviors = section == null ? List.<String>of() : section.getKeys(false).stream()
                .filter(key -> !key.equals("free"))
                .toList();

        return new HuntPreset(name, displayName, yaml.getString("icon", "PAPER"),
                yaml.getStringList(PRESET_KEY + ".description"), behaviors);
    }

    static boolean isValidName(String name) {
        return name.matches("[a-zA-Z0-9_-]+");
    }
}
