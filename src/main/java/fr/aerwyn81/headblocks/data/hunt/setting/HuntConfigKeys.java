package fr.aerwyn81.headblocks.data.hunt.setting;

import com.cryptomorin.xseries.XSound;
import fr.aerwyn81.headblocks.data.HintMode;
import fr.aerwyn81.headblocks.data.Melody;
import fr.aerwyn81.headblocks.data.TieredReward;
import fr.aerwyn81.headblocks.data.head.visual.RenderMode;
import fr.aerwyn81.headblocks.data.hunt.HuntSettings;
import fr.aerwyn81.headblocks.services.ConfigService;
import org.bukkit.Color;

import java.util.List;
import java.util.function.Function;

import static fr.aerwyn81.headblocks.data.hunt.setting.SettingCodecs.*;

public final class HuntConfigKeys {

    public static final boolean DEFAULT_SPIN_ENABLED = false;
    public static final int DEFAULT_SPIN_SPEED = 20;
    public static final boolean DEFAULT_SPIN_LINKED = true;

    public static final HuntSetting<List<String>> HEAD_CLICK_MESSAGES = key("headClick.messages", STRING_LIST, ConfigService::headClickMessages);
    public static final HuntSetting<Boolean> HEAD_CLICK_TITLE_ENABLED = key("headClick.title.enabled", BOOLEAN, ConfigService::headClickTitleEnabled);
    public static final HuntSetting<String> HEAD_CLICK_TITLE_FIRST_LINE = key("headClick.title.firstLine", STRING, ConfigService::headClickTitleFirstLine);
    public static final HuntSetting<String> HEAD_CLICK_TITLE_SUB_TITLE = key("headClick.title.subTitle", STRING, ConfigService::headClickTitleSubTitle);
    public static final HuntSetting<Integer> HEAD_CLICK_TITLE_FADE_IN = key("headClick.title.fadeIn", INTEGER, ConfigService::headClickTitleFadeIn);
    public static final HuntSetting<Integer> HEAD_CLICK_TITLE_STAY = key("headClick.title.stay", INTEGER, ConfigService::headClickTitleStay);
    public static final HuntSetting<Integer> HEAD_CLICK_TITLE_FADE_OUT = key("headClick.title.fadeOut", INTEGER, ConfigService::headClickTitleFadeOut);
    public static final HuntSetting<String> HEAD_CLICK_SOUND_NOT_OWN = key("headClick.sound.found", STRING, ConfigService::headClickNotOwnSound);
    public static final HuntSetting<String> HEAD_CLICK_SOUND_ALREADY_OWN = key("headClick.sound.alreadyOwn", STRING, ConfigService::headClickAlreadyOwnSound);
    public static final HuntSetting<Melody> HEAD_CLICK_MELODY = key("headClick.melody", MELODY, ConfigService::headClickMelody);
    public static final HuntSetting<Double> HEAD_CLICK_MELODY_SPEED = key("headClick.melodySpeed", DOUBLE.map(HuntSettings::clampMelodySpeed), ConfigService::headClickMelodySpeed);
    public static final HuntSetting<Boolean> HEAD_CLICK_FIREWORK_ENABLED = key("headClick.firework.enabled", BOOLEAN, ConfigService::fireworkEnabled);
    public static final HuntSetting<List<String>> HEAD_CLICK_COMMANDS = key("headClick.commands", STRING_LIST, ConfigService::headClickCommands);
    public static final HuntSetting<Boolean> HEAD_CLICK_PUSH_BACK_ENABLED = key("headClick.eject.enabled", BOOLEAN, ConfigService::headClickEjectEnabled);
    public static final HuntSetting<Double> HEAD_CLICK_PUSH_BACK_POWER = key("headClick.eject.power", DOUBLE, ConfigService::headClickEjectPower);

    public static final HuntSetting<List<Color>> HEAD_CLICK_FIREWORK_COLORS = key("headClick.firework.colors", COLOR_LIST, ConfigService::headClickFireworkColors);
    public static final HuntSetting<List<Color>> HEAD_CLICK_FIREWORK_FADE_COLORS = key("headClick.firework.fadeColors", COLOR_LIST, ConfigService::headClickFireworkFadeColors);
    public static final HuntSetting<Boolean> HEAD_CLICK_FIREWORK_FLICKER = key("headClick.firework.flicker", BOOLEAN, ConfigService::fireworkFlickerEnabled);
    public static final HuntSetting<Integer> HEAD_CLICK_FIREWORK_POWER = key("headClick.firework.power", INTEGER, ConfigService::headClickFireworkPower);
    public static final HuntSetting<Boolean> HEAD_CLICK_PARTICLES_ENABLED = key("headClick.particles.enabled", BOOLEAN, ConfigService::headClickParticlesEnabled);
    public static final HuntSetting<String> HEAD_CLICK_PARTICLES_TYPE = key("headClick.particles.alreadyOwn.type", STRING, ConfigService::headClickParticlesAlreadyOwnType);
    public static final HuntSetting<Integer> HEAD_CLICK_PARTICLES_AMOUNT = key("headClick.particles.alreadyOwn.amount", INTEGER, ConfigService::headClickParticlesAmount);
    public static final HuntSetting<List<String>> HEAD_CLICK_PARTICLES_COLORS = key("headClick.particles.alreadyOwn.colors", STRING_LIST, ConfigService::headClickParticlesColors);
    public static final HuntSetting<Boolean> HEAD_CLICK_RANDOMIZE_COMMANDS = key("headClick.randomizeCommands", BOOLEAN, ConfigService::headClickCommandsRandomized);
    public static final HuntSetting<Integer> HEAD_CLICK_SLOTS_REQUIRED = key("headClick.slotsRequired", INTEGER, ConfigService::headClickCommandsSlotsRequired);

    public static final HuntSetting<Boolean> HOLOGRAMS_ENABLED = key("holograms.enabled", BOOLEAN, configService -> null);
    public static final HuntSetting<Boolean> HOLOGRAMS_FOUND_ENABLED = key("holograms.found.enabled", BOOLEAN, ConfigService::hologramsFoundEnabled);
    public static final HuntSetting<Boolean> HOLOGRAMS_NOT_FOUND_ENABLED = key("holograms.notFound.enabled", BOOLEAN, ConfigService::hologramsNotFoundEnabled);
    public static final HuntSetting<List<String>> HOLOGRAMS_FOUND_LINES = key("holograms.found.lines", STRING_LIST, ConfigService::hologramsFoundLines);
    public static final HuntSetting<List<String>> HOLOGRAMS_NOT_FOUND_LINES = key("holograms.notFound.lines", STRING_LIST, ConfigService::hologramsNotFoundLines);

    public static final HuntSetting<Boolean> HINT_ENABLED = key("hints.enabled", BOOLEAN, configService -> configService.hintDistanceBlocks() > 0);
    public static final HuntSetting<Integer> HINT_DISTANCE = key("hints.distance", INTEGER, ConfigService::hintDistanceBlocks);
    public static final HuntSetting<Integer> HINT_FREQUENCY = key("hints.frequency", INTEGER, ConfigService::hintFrequency);
    public static final HuntSetting<String> HINT_MESSAGE = key("hints.message", STRING, ConfigService::hintActionBarMessage);
    public static final HuntSetting<HintMode> HINT_MODE = key("hints.mode", SettingCodecs.HINT_MODE, configService -> null);

    public static final HuntSetting<XSound> HINT_SOUND = key("hints.sound.sound", SOUND, ConfigService::hintSoundType);
    public static final HuntSetting<Integer> HINT_SOUND_VOLUME = key("hints.sound.volume", INTEGER, ConfigService::hintSoundVolume);

    public static final HuntSetting<Boolean> SPIN_ENABLED = key("spin.enabled", BOOLEAN, configService -> DEFAULT_SPIN_ENABLED);
    public static final HuntSetting<Integer> SPIN_SPEED = key("spin.speed", INTEGER, configService -> DEFAULT_SPIN_SPEED);
    public static final HuntSetting<Boolean> SPIN_LINKED = key("spin.linked", BOOLEAN, configService -> DEFAULT_SPIN_LINKED);

    public static final HuntSetting<RenderMode> RENDERING_MODE = key("rendering.mode", RENDER_MODE, ConfigService::renderingMode);
    public static final HuntSetting<Double> RENDERING_SCALE = key("rendering.scale", DOUBLE.map(scale -> Math.max(0.1, scale)), ConfigService::renderingScale);
    public static final HuntSetting<Boolean> RENDERING_GLOW = key("rendering.glow", BOOLEAN, ConfigService::renderingGlow);
    public static final HuntSetting<Integer> RENDERING_REVEAL_DISTANCE = key("rendering.revealDistance", INTEGER.map(HuntSettings::clampDistance), ConfigService::renderingRevealDistance);

    public static final HuntSetting<Boolean> PARTICLES_FOUND_ENABLED = key("particles.found.enabled", BOOLEAN, ConfigService::particlesFoundEnabled);
    public static final HuntSetting<String> PARTICLES_FOUND_TYPE = key("particles.found.type", STRING, ConfigService::particlesFoundType);
    public static final HuntSetting<Integer> PARTICLES_FOUND_AMOUNT = key("particles.found.amount", INTEGER, ConfigService::particlesFoundAmount);
    public static final HuntSetting<Boolean> PARTICLES_NOT_FOUND_ENABLED = key("particles.notFound.enabled", BOOLEAN, ConfigService::particlesNotFoundEnabled);
    public static final HuntSetting<String> PARTICLES_NOT_FOUND_TYPE = key("particles.notFound.type", STRING, ConfigService::particlesNotFoundType);
    public static final HuntSetting<Integer> PARTICLES_NOT_FOUND_AMOUNT = key("particles.notFound.amount", INTEGER, ConfigService::particlesNotFoundAmount);

    public static final HuntSetting<List<String>> PARTICLES_FOUND_COLORS = key("particles.found.colors", STRING_LIST, ConfigService::particlesFoundColors);
    public static final HuntSetting<List<String>> PARTICLES_NOT_FOUND_COLORS = key("particles.notFound.colors", STRING_LIST, ConfigService::particlesNotFoundColors);

    public static final HuntSetting<List<String>> HOLOGRAMS_ADVANCED_LINES = key("holograms.advanced.lines", STRING_LIST, ConfigService::hologramsAdvancedLines);
    public static final HuntSetting<String> HOLOGRAMS_ADVANCED_FOUND = key("holograms.advanced.foundPlaceholder", STRING, ConfigService::hologramAdvancedFoundPlaceholder);
    public static final HuntSetting<String> HOLOGRAMS_ADVANCED_NOT_FOUND = key("holograms.advanced.notFoundPlaceholder", STRING, ConfigService::hologramAdvancedNotFoundPlaceholder);

    public static final HuntSetting<Boolean> PREVENT_COMMANDS_ON_TIER = key("preventCommandsOnTieredRewardsLevel", BOOLEAN, ConfigService::preventCommandsOnTieredRewardsLevel);
    public static final HuntSetting<Boolean> PREVENT_MESSAGES_ON_TIER = key("preventMessagesOnTieredRewardsLevel", BOOLEAN, ConfigService::preventMessagesOnTieredRewardsLevel);

    public static final HuntSetting<Boolean> HIDE_FOUND_HEADS = key("hideFoundHeads", BOOLEAN, ConfigService::isHideFoundHeads);

    public static final HuntSetting<Integer> PROGRESS_BAR_BARS = key("progressBar.totalBars", INTEGER, ConfigService::progressBarBars);
    public static final HuntSetting<String> PROGRESS_BAR_SYMBOL = key("progressBar.symbol", STRING, ConfigService::progressBarSymbol);
    public static final HuntSetting<String> PROGRESS_BAR_COMPLETED_COLOR = key("progressBar.completedColor", STRING, ConfigService::progressBarCompletedColor);
    public static final HuntSetting<String> PROGRESS_BAR_NOT_COMPLETED_COLOR = key("progressBar.notCompletedColor", STRING, ConfigService::progressBarNotCompletedColor);

    public static final HuntSetting<List<TieredReward>> TIERED_REWARDS = key("tieredRewards", SettingCodecs.TIERED_REWARDS, ConfigService::tieredRewards);

    public static final List<HuntSetting<?>> ALL = List.of(
            HEAD_CLICK_MESSAGES, HEAD_CLICK_TITLE_ENABLED, HEAD_CLICK_TITLE_FIRST_LINE, HEAD_CLICK_TITLE_SUB_TITLE,
            HEAD_CLICK_TITLE_FADE_IN, HEAD_CLICK_TITLE_STAY, HEAD_CLICK_TITLE_FADE_OUT, HEAD_CLICK_SOUND_NOT_OWN,
            HEAD_CLICK_SOUND_ALREADY_OWN, HEAD_CLICK_MELODY, HEAD_CLICK_MELODY_SPEED, HEAD_CLICK_FIREWORK_ENABLED,
            HEAD_CLICK_COMMANDS, HEAD_CLICK_PUSH_BACK_ENABLED, HEAD_CLICK_PUSH_BACK_POWER,
            HEAD_CLICK_FIREWORK_COLORS, HEAD_CLICK_FIREWORK_FADE_COLORS, HEAD_CLICK_FIREWORK_FLICKER,
            HEAD_CLICK_FIREWORK_POWER, HEAD_CLICK_PARTICLES_ENABLED, HEAD_CLICK_PARTICLES_TYPE,
            HEAD_CLICK_PARTICLES_AMOUNT, HEAD_CLICK_PARTICLES_COLORS, HEAD_CLICK_RANDOMIZE_COMMANDS,
            HEAD_CLICK_SLOTS_REQUIRED,
            HOLOGRAMS_ENABLED, HOLOGRAMS_FOUND_ENABLED, HOLOGRAMS_NOT_FOUND_ENABLED, HOLOGRAMS_FOUND_LINES,
            HOLOGRAMS_NOT_FOUND_LINES,
            HINT_ENABLED, HINT_DISTANCE, HINT_FREQUENCY, HINT_MESSAGE, HINT_MODE, HINT_SOUND, HINT_SOUND_VOLUME,
            SPIN_ENABLED, SPIN_SPEED, SPIN_LINKED,
            RENDERING_MODE, RENDERING_SCALE, RENDERING_GLOW, RENDERING_REVEAL_DISTANCE,
            PARTICLES_FOUND_ENABLED, PARTICLES_FOUND_TYPE, PARTICLES_FOUND_AMOUNT,
            PARTICLES_NOT_FOUND_ENABLED, PARTICLES_NOT_FOUND_TYPE, PARTICLES_NOT_FOUND_AMOUNT,
            PARTICLES_FOUND_COLORS, PARTICLES_NOT_FOUND_COLORS,
            HOLOGRAMS_ADVANCED_LINES, HOLOGRAMS_ADVANCED_FOUND, HOLOGRAMS_ADVANCED_NOT_FOUND,
            PREVENT_COMMANDS_ON_TIER, PREVENT_MESSAGES_ON_TIER, HIDE_FOUND_HEADS,
            PROGRESS_BAR_BARS, PROGRESS_BAR_SYMBOL, PROGRESS_BAR_COMPLETED_COLOR, PROGRESS_BAR_NOT_COMPLETED_COLOR,
            TIERED_REWARDS);

    private HuntConfigKeys() {
    }

    private static <T> HuntSetting<T> key(String path, SettingCodec<T> codec, Function<ConfigService, T> global) {
        return new HuntSetting<>(path, codec, global);
    }
}
