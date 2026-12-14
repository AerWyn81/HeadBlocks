package fr.aerwyn81.headblocks.data.hunt;

import fr.aerwyn81.headblocks.data.HintMode;
import fr.aerwyn81.headblocks.data.Melody;
import fr.aerwyn81.headblocks.data.TieredReward;
import fr.aerwyn81.headblocks.data.head.visual.RenderMode;
import fr.aerwyn81.headblocks.data.hunt.setting.HuntSetting;
import fr.aerwyn81.headblocks.services.ConfigService;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static fr.aerwyn81.headblocks.data.hunt.setting.HuntConfigKeys.*;

public class HuntConfig {

    private final ConfigService configService;
    private final Map<HuntSetting<?>, Object> overrides = new ConcurrentHashMap<>();

    public HuntConfig(ConfigService configService) {
        this.configService = configService;
    }

    @SuppressWarnings("unchecked")
    public <T> T get(HuntSetting<T> setting) {
        var value = overrides.get(setting);
        return value != null ? (T) value : setting.globalValue(configService);
    }

    @SuppressWarnings("unchecked")
    public <T> T override(HuntSetting<T> setting) {
        return (T) overrides.get(setting);
    }

    public <T> void set(HuntSetting<T> setting, T value) {
        if (value == null) {
            overrides.remove(setting);
        } else {
            overrides.put(setting, value);
        }
    }

    public boolean isOverridden(HuntSetting<?> setting) {
        return overrides.containsKey(setting);
    }

    public void reset(HuntSetting<?> setting) {
        overrides.remove(setting);
    }

    public List<String> getHeadClickMessages() {
        return get(HEAD_CLICK_MESSAGES);
    }

    public void setHeadClickMessages(List<String> messages) {
        set(HEAD_CLICK_MESSAGES, messages);
    }

    public boolean isHeadClickTitleEnabled() {
        return get(HEAD_CLICK_TITLE_ENABLED);
    }

    public void setHeadClickTitleEnabled(Boolean enabled) {
        set(HEAD_CLICK_TITLE_ENABLED, enabled);
    }

    public String getHeadClickTitleFirstLine() {
        return get(HEAD_CLICK_TITLE_FIRST_LINE);
    }

    public void setHeadClickTitleFirstLine(String line) {
        set(HEAD_CLICK_TITLE_FIRST_LINE, line);
    }

    public String getHeadClickTitleSubTitle() {
        return get(HEAD_CLICK_TITLE_SUB_TITLE);
    }

    public void setHeadClickTitleSubTitle(String subTitle) {
        set(HEAD_CLICK_TITLE_SUB_TITLE, subTitle);
    }

    public int getHeadClickTitleFadeIn() {
        return get(HEAD_CLICK_TITLE_FADE_IN);
    }

    public void setHeadClickTitleFadeIn(Integer fadeIn) {
        set(HEAD_CLICK_TITLE_FADE_IN, fadeIn);
    }

    public int getHeadClickTitleStay() {
        return get(HEAD_CLICK_TITLE_STAY);
    }

    public void setHeadClickTitleStay(Integer stay) {
        set(HEAD_CLICK_TITLE_STAY, stay);
    }

    public int getHeadClickTitleFadeOut() {
        return get(HEAD_CLICK_TITLE_FADE_OUT);
    }

    public void setHeadClickTitleFadeOut(Integer fadeOut) {
        set(HEAD_CLICK_TITLE_FADE_OUT, fadeOut);
    }

    public String getHeadClickSoundFound() {
        return get(HEAD_CLICK_SOUND_NOT_OWN);
    }

    public void setHeadClickSoundFound(String sound) {
        set(HEAD_CLICK_SOUND_NOT_OWN, sound);
    }

    public String getHeadClickSoundAlreadyOwn() {
        return get(HEAD_CLICK_SOUND_ALREADY_OWN);
    }

    public void setHeadClickSoundAlreadyOwn(String sound) {
        set(HEAD_CLICK_SOUND_ALREADY_OWN, sound);
    }

    public Melody getHeadClickMelody() {
        return get(HEAD_CLICK_MELODY);
    }

    public double getHeadClickMelodySpeed() {
        return get(HEAD_CLICK_MELODY_SPEED);
    }

    public boolean isFireworkEnabled() {
        return get(HEAD_CLICK_FIREWORK_ENABLED);
    }

    public void setFireworkEnabled(Boolean enabled) {
        set(HEAD_CLICK_FIREWORK_ENABLED, enabled);
    }

    public List<String> getHeadClickCommands() {
        return get(HEAD_CLICK_COMMANDS);
    }

    public void setHeadClickCommands(List<String> commands) {
        set(HEAD_CLICK_COMMANDS, commands);
    }

    public boolean isHeadClickEjectEnabled() {
        return get(HEAD_CLICK_PUSH_BACK_ENABLED);
    }

    public void setHeadClickEjectEnabled(Boolean enabled) {
        set(HEAD_CLICK_PUSH_BACK_ENABLED, enabled);
    }

    public double getHeadClickEjectPower() {
        return get(HEAD_CLICK_PUSH_BACK_POWER);
    }

    public void setHeadClickEjectPower(Double power) {
        set(HEAD_CLICK_PUSH_BACK_POWER, power);
    }

    public boolean isHologramsEnabled() {
        var enabled = override(HOLOGRAMS_ENABLED);
        return enabled != null ? enabled : isHologramsFoundEnabled() || isHologramsNotFoundEnabled();
    }

    public void setHologramsEnabled(Boolean enabled) {
        set(HOLOGRAMS_ENABLED, enabled);
    }

    public boolean isHologramsFoundEnabled() {
        return get(HOLOGRAMS_FOUND_ENABLED);
    }

    public void setHologramsFoundEnabled(Boolean enabled) {
        set(HOLOGRAMS_FOUND_ENABLED, enabled);
    }

    public boolean isHologramsNotFoundEnabled() {
        return get(HOLOGRAMS_NOT_FOUND_ENABLED);
    }

    public void setHologramsNotFoundEnabled(Boolean enabled) {
        set(HOLOGRAMS_NOT_FOUND_ENABLED, enabled);
    }

    public List<String> getHologramsFoundLines() {
        return get(HOLOGRAMS_FOUND_LINES);
    }

    public void setHologramsFoundLines(List<String> lines) {
        set(HOLOGRAMS_FOUND_LINES, lines);
    }

    public List<String> getHologramsNotFoundLines() {
        return get(HOLOGRAMS_NOT_FOUND_LINES);
    }

    public void setHologramsNotFoundLines(List<String> lines) {
        set(HOLOGRAMS_NOT_FOUND_LINES, lines);
    }

    public boolean isHintsEnabled() {
        return get(HINT_ENABLED);
    }

    public void setHintsEnabled(Boolean enabled) {
        set(HINT_ENABLED, enabled);
    }

    public int getHintDistance() {
        return get(HINT_DISTANCE);
    }

    public void setHintDistance(Integer distance) {
        set(HINT_DISTANCE, distance);
    }

    public int getHintFrequency() {
        return get(HINT_FREQUENCY);
    }

    public void setHintFrequency(Integer frequency) {
        set(HINT_FREQUENCY, frequency);
    }

    public String getHintMessage() {
        return get(HINT_MESSAGE);
    }

    public HintMode getHintMode() {
        return get(HINT_MODE);
    }

    public boolean isSpinEnabled() {
        return get(SPIN_ENABLED);
    }

    public void setSpinEnabled(Boolean enabled) {
        set(SPIN_ENABLED, enabled);
    }

    public int getSpinSpeed() {
        return get(SPIN_SPEED);
    }

    public void setSpinSpeed(Integer speed) {
        set(SPIN_SPEED, speed);
    }

    public boolean isSpinLinked() {
        return get(SPIN_LINKED);
    }

    public void setSpinLinked(Boolean linked) {
        set(SPIN_LINKED, linked);
    }

    public RenderMode getRenderMode() {
        return get(RENDERING_MODE);
    }

    public void setRenderMode(RenderMode renderMode) {
        set(RENDERING_MODE, renderMode);
    }

    public double getRenderScale() {
        return get(RENDERING_SCALE);
    }

    public void setRenderScale(Double renderScale) {
        set(RENDERING_SCALE, renderScale);
    }

    public boolean isRenderGlow() {
        return get(RENDERING_GLOW);
    }

    public void setRenderGlow(Boolean renderGlow) {
        set(RENDERING_GLOW, renderGlow);
    }

    public int getRevealDistance() {
        return get(RENDERING_REVEAL_DISTANCE);
    }

    public void setRevealDistance(Integer distance) {
        set(RENDERING_REVEAL_DISTANCE, distance);
    }

    public boolean isParticlesFoundEnabled() {
        return get(PARTICLES_FOUND_ENABLED);
    }

    public void setParticlesFoundEnabled(Boolean enabled) {
        set(PARTICLES_FOUND_ENABLED, enabled);
    }

    public boolean isParticlesNotFoundEnabled() {
        return get(PARTICLES_NOT_FOUND_ENABLED);
    }

    public void setParticlesNotFoundEnabled(Boolean enabled) {
        set(PARTICLES_NOT_FOUND_ENABLED, enabled);
    }

    public String getParticlesNotFoundType() {
        return get(PARTICLES_NOT_FOUND_TYPE);
    }

    public void setParticlesNotFoundType(String type) {
        set(PARTICLES_NOT_FOUND_TYPE, type);
    }

    public int getParticlesNotFoundAmount() {
        return get(PARTICLES_NOT_FOUND_AMOUNT);
    }

    public void setParticlesNotFoundAmount(Integer amount) {
        set(PARTICLES_NOT_FOUND_AMOUNT, amount);
    }

    public String getParticlesFoundType() {
        return get(PARTICLES_FOUND_TYPE);
    }

    public void setParticlesFoundType(String type) {
        set(PARTICLES_FOUND_TYPE, type);
    }

    public int getParticlesFoundAmount() {
        return get(PARTICLES_FOUND_AMOUNT);
    }

    public void setParticlesFoundAmount(Integer amount) {
        set(PARTICLES_FOUND_AMOUNT, amount);
    }

    public List<TieredReward> getTieredRewards() {
        return get(TIERED_REWARDS);
    }

    public void setTieredRewards(List<TieredReward> tieredRewards) {
        set(TIERED_REWARDS, tieredRewards);
    }
}
