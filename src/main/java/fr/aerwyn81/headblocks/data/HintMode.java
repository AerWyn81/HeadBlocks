package fr.aerwyn81.headblocks.data;

import fr.aerwyn81.headblocks.services.LanguageService;

public enum HintMode {
    SOUND,
    ACTIONBAR;

    public static HintMode of(String value) {
        if (value == null) {
            return null;
        }
        for (HintMode mode : values()) {
            if (mode.name().equalsIgnoreCase(value.trim())) {
                return mode;
            }
        }
        return null;
    }

    public String getLocalizedName(LanguageService ls) {
        return switch (this) {
            case SOUND -> ls.message("Other.Sound");
            case ACTIONBAR -> ls.message("Other.ActionBar");
        };
    }

    public HintMode next() {
        return switch (this) {
            case SOUND -> ACTIONBAR;
            case ACTIONBAR -> SOUND;
        };
    }
}
