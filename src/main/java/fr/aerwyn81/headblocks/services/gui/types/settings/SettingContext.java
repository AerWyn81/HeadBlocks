package fr.aerwyn81.headblocks.services.gui.types.settings;

import fr.aerwyn81.headblocks.data.HintMode;
import fr.aerwyn81.headblocks.data.head.visual.RenderMode;
import fr.aerwyn81.headblocks.data.hunt.HBHunt;
import fr.aerwyn81.headblocks.data.hunt.HuntConfig;
import fr.aerwyn81.headblocks.data.hunt.behavior.Behavior;
import fr.aerwyn81.headblocks.data.hunt.setting.HuntSetting;
import fr.aerwyn81.headblocks.holograms.EnumTypeHologram;

public record SettingContext(HBHunt hunt, EnumTypeHologram hologramType) {

    public HuntConfig config() {
        return hunt.getConfig();
    }

    public boolean on(HuntSetting<Boolean> setting) {
        return Boolean.TRUE.equals(config().get(setting));
    }

    public boolean floating() {
        return config().getRenderMode() == RenderMode.DISPLAY;
    }

    public boolean hologramsOn() {
        return config().isHologramsEnabled();
    }

    public boolean hintMode(HintMode excluded) {
        return on(fr.aerwyn81.headblocks.data.hunt.setting.HuntConfigKeys.HINT_ENABLED) && config().getHintMode() != excluded;
    }

    public boolean forcedHiding() {
        return hunt.getBehaviors().stream().anyMatch(Behavior::hidesFoundHeads);
    }
}
