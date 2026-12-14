package fr.aerwyn81.headblocks.data.hunt.setting;

import org.bukkit.configuration.ConfigurationSection;

import java.util.function.UnaryOperator;

public interface SettingCodec<T> {

    T read(ConfigurationSection section, String path);

    void write(ConfigurationSection section, String path, T value);

    default SettingCodec<T> map(UnaryOperator<T> normalize) {
        var base = this;
        return new SettingCodec<>() {
            @Override
            public T read(ConfigurationSection section, String path) {
                var value = base.read(section, path);
                return value == null ? null : normalize.apply(value);
            }

            @Override
            public void write(ConfigurationSection section, String path, T value) {
                base.write(section, path, value);
            }
        };
    }
}
