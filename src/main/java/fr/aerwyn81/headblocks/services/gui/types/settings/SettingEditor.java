package fr.aerwyn81.headblocks.services.gui.types.settings;

import fr.aerwyn81.headblocks.services.LanguageService;

import java.util.List;

public interface SettingEditor<T> {
    String display(T value, LanguageService language);

    List<String> controls(LanguageService language);

    void onClick(SettingClick<T> click);

    default void onReset(SettingClick<T> click, Runnable reset) {
        reset.run();
    }
}
