package fr.aerwyn81.headblocks.data.hunt.setting;

import com.cryptomorin.xseries.XSound;
import fr.aerwyn81.headblocks.data.HintMode;
import fr.aerwyn81.headblocks.data.Melody;
import fr.aerwyn81.headblocks.data.TieredReward;
import fr.aerwyn81.headblocks.data.head.visual.RenderMode;
import fr.aerwyn81.headblocks.utils.internal.LogUtil;
import org.bukkit.Color;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

public final class SettingCodecs {

    public static final SettingCodec<Boolean> BOOLEAN = simple(ConfigurationSection::getBoolean);
    public static final SettingCodec<Integer> INTEGER = simple(ConfigurationSection::getInt);
    public static final SettingCodec<Double> DOUBLE = simple(ConfigurationSection::getDouble);
    public static final SettingCodec<String> STRING = simple(ConfigurationSection::getString);
    public static final SettingCodec<List<String>> STRING_LIST = simple((section, path) -> new ArrayList<>(section.getStringList(path)));

    public static final SettingCodec<Melody> MELODY = new SettingCodec<>() {
        @Override
        public Melody read(ConfigurationSection section, String path) {
            return Melody.parse(section.getStringList(path));
        }

        @Override
        public void write(ConfigurationSection section, String path, Melody value) {
            section.set(path, value.toEntries());
        }
    };

    public static final SettingCodec<List<Color>> COLOR_LIST = new SettingCodec<>() {
        @Override
        public List<Color> read(ConfigurationSection section, String path) {
            var colors = new ArrayList<Color>();
            for (String color : section.getStringList(path)) {
                try {
                    var rgb = color.split(",");
                    colors.add(Color.fromRGB(Integer.parseInt(rgb[0].trim()), Integer.parseInt(rgb[1].trim()), Integer.parseInt(rgb[2].trim())));
                } catch (Exception ex) {
                    LogUtil.error("Cannot parse RGB color of {0}. Format is : r,g,b", color);
                }
            }
            return colors;
        }

        @Override
        public void write(ConfigurationSection section, String path, List<Color> value) {
            section.set(path, value.stream().map(color -> color.getRed() + "," + color.getGreen() + "," + color.getBlue()).toList());
        }
    };

    public static final SettingCodec<XSound> SOUND = new SettingCodec<>() {
        @Override
        public XSound read(ConfigurationSection section, String path) {
            var raw = section.getString(path);
            var sound = raw == null ? null : XSound.of(raw).orElse(null);
            if (sound == null) {
                LogUtil.error("Error, cannot parse sound of \"{0}\".", raw);
            }
            return sound;
        }

        @Override
        public void write(ConfigurationSection section, String path, XSound value) {
            section.set(path, value.name());
        }
    };

    public static final SettingCodec<RenderMode> RENDER_MODE = enumCodec(RenderMode::of, RenderMode::name, "rendering mode");
    public static final SettingCodec<HintMode> HINT_MODE = enumCodec(HintMode::of, HintMode::name, "hint mode");

    public static final SettingCodec<List<TieredReward>> TIERED_REWARDS = new SettingCodec<>() {
        @Override
        public List<TieredReward> read(ConfigurationSection section, String path) {
            var levels = section.getConfigurationSection(path);
            if (levels == null) {
                return null;
            }

            var rewards = new ArrayList<TieredReward>();
            for (String level : levels.getKeys(false)) {
                try {
                    var reward = readTieredReward(levels, level);
                    if (reward != null) {
                        rewards.add(reward);
                    }
                } catch (Exception ex) {
                    LogUtil.error("Cannot read tiered reward level \"{0}\": {1}", level, ex.getMessage());
                }
            }
            return rewards.isEmpty() ? null : rewards;
        }

        @Override
        public void write(ConfigurationSection section, String path, List<TieredReward> value) {
            section.set(path, null);
            for (TieredReward reward : value) {
                writeTieredReward(section, path + "." + reward.level(), reward);
            }
        }
    };

    private SettingCodecs() {
    }

    private interface Reader<T> {
        T read(ConfigurationSection section, String path);
    }

    private static <T> SettingCodec<T> simple(Reader<T> reader) {
        return new SettingCodec<>() {
            @Override
            public T read(ConfigurationSection section, String path) {
                return reader.read(section, path);
            }

            @Override
            public void write(ConfigurationSection section, String path, T value) {
                section.set(path, value);
            }
        };
    }

    private static <T> SettingCodec<T> enumCodec(Function<String, T> parse, Function<T, String> name, String label) {
        return new SettingCodec<>() {
            @Override
            public T read(ConfigurationSection section, String path) {
                var raw = section.getString(path);
                var value = parse.apply(raw);
                if (value == null) {
                    LogUtil.warning("Unknown {0} {1}, falling back to the global one.", label, raw);
                }
                return value;
            }

            @Override
            public void write(ConfigurationSection section, String path, T value) {
                section.set(path, name.apply(value));
            }
        };
    }

    private static TieredReward readTieredReward(ConfigurationSection levels, String level) {
        var messages = levels.getStringList(level + ".messages");
        var commands = levels.getStringList(level + ".commands");
        var broadcast = levels.getStringList(level + ".broadcast");
        int slotsRequired = levels.getInt(level + ".slotsRequired", -1);
        boolean isRandom = levels.getBoolean(level + ".randomizeCommands", false);

        if (messages.isEmpty() && commands.isEmpty() && broadcast.isEmpty() && slotsRequired == -1) {
            return null;
        }
        return new TieredReward(Integer.parseInt(level), messages, commands, broadcast, slotsRequired, isRandom);
    }

    private static void writeTieredReward(ConfigurationSection section, String key, TieredReward reward) {
        if (!reward.messages().isEmpty()) {
            section.set(key + ".messages", reward.messages());
        }
        if (!reward.commands().isEmpty()) {
            section.set(key + ".commands", reward.commands());
        }
        if (!reward.broadcastMessages().isEmpty()) {
            section.set(key + ".broadcast", reward.broadcastMessages());
        }
        if (reward.slotsRequired() != -1) {
            section.set(key + ".slotsRequired", reward.slotsRequired());
        }
        if (reward.isRandom()) {
            section.set(key + ".randomizeCommands", true);
        }
    }
}
