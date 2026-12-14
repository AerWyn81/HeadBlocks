package fr.aerwyn81.headblocks.data.hunt.setting;

import fr.aerwyn81.headblocks.services.ConfigService;

import java.util.function.Function;

public record HuntSetting<T>(String path, SettingCodec<T> codec, Function<ConfigService, T> global) {

    public T globalValue(ConfigService configService) {
        return global.apply(configService);
    }
}
