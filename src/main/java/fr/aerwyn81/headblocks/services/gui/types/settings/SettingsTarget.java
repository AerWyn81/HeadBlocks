package fr.aerwyn81.headblocks.services.gui.types.settings;

import fr.aerwyn81.headblocks.data.hunt.HBHunt;
import fr.aerwyn81.headblocks.data.hunt.setting.HuntSetting;
import org.bukkit.entity.Player;

public interface SettingsTarget {
    HBHunt hunt();

    String huntId();

    boolean draft();

    void saved(HuntSetting<?> setting);

    void back(Player player);
}
