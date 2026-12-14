package fr.aerwyn81.headblocks.utils.config;

import fr.aerwyn81.headblocks.data.hunt.setting.HuntConfigKeys;
import fr.aerwyn81.headblocks.utils.internal.LogUtil;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

public final class LegacySpinMigration {
    private static final String HUNT_SPIN = "config.spin.";

    private LegacySpinMigration() {
    }

    public static int migrate(File configFile, File huntsDir) {
        if (configFile == null || !configFile.isFile()) {
            return 0;
        }

        var config = YamlConfiguration.loadConfiguration(configFile);
        if (!config.isConfigurationSection("spin")) {
            return 0;
        }

        var legacy = new LinkedHashMap<String, Object>();
        legacy.put("enabled", config.getBoolean("spin.enabled", true));
        legacy.put("speed", config.getInt("spin.speed", 1));
        legacy.put("linked", config.getBoolean("spin.linked", true));

        var defaults = Map.<String, Object>of("enabled", HuntConfigKeys.DEFAULT_SPIN_ENABLED,
                "speed", HuntConfigKeys.DEFAULT_SPIN_SPEED, "linked", HuntConfigKeys.DEFAULT_SPIN_LINKED);
        legacy.entrySet().removeIf(entry -> entry.getValue().equals(defaults.get(entry.getKey())));
        if (legacy.isEmpty()) {
            return 0;
        }

        if (!huntsDir.exists() && !huntsDir.mkdirs()) {
            LogUtil.error("Failed to create hunts directory: {0}", huntsDir.getAbsolutePath());
            return 0;
        }

        var defaultHunt = new File(huntsDir, "default.yml");
        if (!defaultHunt.exists()) {
            writeMissing(defaultHunt, legacy);
        }

        int migrated = 0;
        var files = huntsDir.listFiles((dir, name) -> name.endsWith(".yml"));
        for (var file : files == null ? new File[0] : files) {
            if (writeMissing(file, legacy)) {
                migrated++;
            }
        }

        if (migrated > 0) {
            LogUtil.success("Spin is now set per hunt: the former global spin settings were copied to {0} hunt(s).", migrated);
        }
        return migrated;
    }

    private static boolean writeMissing(File file, Map<String, Object> legacy) {
        var hunt = file.exists() ? YamlFiles.loadOrNull(file) : new YamlConfiguration();
        if (hunt == null) {
            return false;
        }

        boolean changed = false;
        for (var entry : legacy.entrySet()) {
            if (!hunt.contains(HUNT_SPIN + entry.getKey())) {
                hunt.set(HUNT_SPIN + entry.getKey(), entry.getValue());
                changed = true;
            }
        }

        if (!changed) {
            return false;
        }

        try {
            hunt.save(file);
            return true;
        } catch (IOException e) {
            LogUtil.error("Failed to move the spin settings into the hunt file {0}: {1}", file.getName(), e.getMessage());
            return false;
        }
    }
}
