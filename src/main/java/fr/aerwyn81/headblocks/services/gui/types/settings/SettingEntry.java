package fr.aerwyn81.headblocks.services.gui.types.settings;

import fr.aerwyn81.headblocks.data.hunt.HuntConfig;
import fr.aerwyn81.headblocks.data.hunt.setting.HuntSetting;
import org.bukkit.Material;

import java.util.function.Function;
import java.util.function.Predicate;

public record SettingEntry<T>(HuntSetting<T> setting, Material icon, SettingEditor<T> editor,
                              Function<HuntConfig, T> effective, Predicate<SettingContext> shown,
                              Predicate<SettingContext> locked, String lockedKey,
                              Predicate<SettingContext> hidesDetails, String placeholdersKey) {

    public static <T> SettingEntry<T> of(HuntSetting<T> setting, Material icon, SettingEditor<T> editor) {
        return new SettingEntry<>(setting, icon, editor, config -> config.get(setting), context -> true,
                context -> false, null, context -> false, null);
    }

    public SettingEntry<T> showing(Function<HuntConfig, T> value) {
        return new SettingEntry<>(setting, icon, editor, value, shown, locked, lockedKey, hidesDetails, placeholdersKey);
    }

    public SettingEntry<T> when(Predicate<SettingContext> condition) {
        return new SettingEntry<>(setting, icon, editor, effective, condition, locked, lockedKey, hidesDetails, placeholdersKey);
    }

    public SettingEntry<T> lockedWhen(Predicate<SettingContext> condition, String reasonKey) {
        return new SettingEntry<>(setting, icon, editor, effective, shown, condition, reasonKey, hidesDetails, placeholdersKey);
    }

    public SettingEntry<T> detailsHiddenWhen(Predicate<SettingContext> condition) {
        return new SettingEntry<>(setting, icon, editor, effective, shown, locked, lockedKey, condition, placeholdersKey);
    }

    public SettingEntry<T> placeholders(String kind) {
        return new SettingEntry<>(setting, icon, editor, effective, shown, locked, lockedKey, hidesDetails,
                "Gui.SettingPlaceholders." + kind);
    }

    public String nameKey() {
        return "Gui.Setting." + setting.path() + ".Name";
    }

    public String loreKey() {
        return "Gui.Setting." + setting.path() + ".Lore";
    }
}
