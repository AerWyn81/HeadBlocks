package fr.aerwyn81.headblocks.services.gui.types.settings;

import com.cryptomorin.xseries.XSound;
import fr.aerwyn81.headblocks.data.HintMode;
import fr.aerwyn81.headblocks.data.hunt.HuntConfig;
import fr.aerwyn81.headblocks.holograms.EnumTypeHologram;
import org.bukkit.Color;
import org.bukkit.Material;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import static fr.aerwyn81.headblocks.data.hunt.setting.HuntConfigKeys.*;
import static fr.aerwyn81.headblocks.services.gui.types.settings.SettingEditors.*;

public enum HuntSettingsPage {
    CLICK("Click", Material.TARGET, List.of(
            group("Messages", Material.WHITE_STAINED_GLASS_PANE,
                    SettingEntry.of(HEAD_CLICK_MESSAGES, Material.PAPER, lines()).placeholders("Found"),
                    SettingEntry.of(HEAD_CLICK_TITLE_ENABLED, Material.OAK_SIGN, toggle()).detailsHiddenWhen(c -> !c.on(HEAD_CLICK_TITLE_ENABLED)),
                    SettingEntry.of(HEAD_CLICK_TITLE_FIRST_LINE, Material.NAME_TAG, text()).placeholders("Title").when(c -> c.on(HEAD_CLICK_TITLE_ENABLED)),
                    SettingEntry.of(HEAD_CLICK_TITLE_SUB_TITLE, Material.NAME_TAG, text()).placeholders("Title").when(c -> c.on(HEAD_CLICK_TITLE_ENABLED)),
                    SettingEntry.of(HEAD_CLICK_TITLE_FADE_IN, Material.CLOCK, integer(1, 10, 0, 200)).when(c -> c.on(HEAD_CLICK_TITLE_ENABLED)),
                    SettingEntry.of(HEAD_CLICK_TITLE_STAY, Material.CLOCK, integer(5, 20, 0, 400)).when(c -> c.on(HEAD_CLICK_TITLE_ENABLED)),
                    SettingEntry.of(HEAD_CLICK_TITLE_FADE_OUT, Material.CLOCK, integer(1, 10, 0, 200)).when(c -> c.on(HEAD_CLICK_TITLE_ENABLED))),
            group("Sounds", Material.LIGHT_BLUE_STAINED_GLASS_PANE,
                    SettingEntry.of(HEAD_CLICK_SOUND_NOT_OWN, Material.NOTE_BLOCK, sound(true)),
                    SettingEntry.of(HEAD_CLICK_SOUND_ALREADY_OWN, Material.NOTE_BLOCK, sound(true)),
                    SettingEntry.of(HEAD_CLICK_MELODY_SPEED, Material.JUKEBOX, decimal(0.25, 0.05, 0.25, 4))),
            group("Firework", Material.ORANGE_STAINED_GLASS_PANE,
                    SettingEntry.of(HEAD_CLICK_FIREWORK_ENABLED, Material.FIREWORK_ROCKET, toggle()).detailsHiddenWhen(c -> !c.on(HEAD_CLICK_FIREWORK_ENABLED)),
                    SettingEntry.of(HEAD_CLICK_FIREWORK_COLORS, Material.RED_DYE, parsed(HuntSettingsPage::colors, HuntSettingsPage::colorsText, "Gui.SettingColorsPrompt")).when(c -> c.on(HEAD_CLICK_FIREWORK_ENABLED)),
                    SettingEntry.of(HEAD_CLICK_FIREWORK_FADE_COLORS, Material.ORANGE_DYE, parsed(HuntSettingsPage::colors, HuntSettingsPage::colorsText, "Gui.SettingColorsPrompt")).when(c -> c.on(HEAD_CLICK_FIREWORK_ENABLED)),
                    SettingEntry.of(HEAD_CLICK_FIREWORK_FLICKER, Material.GLOWSTONE_DUST, toggle()).when(c -> c.on(HEAD_CLICK_FIREWORK_ENABLED)),
                    SettingEntry.of(HEAD_CLICK_FIREWORK_POWER, Material.GUNPOWDER, integer(1, 1, 0, 3)).when(c -> c.on(HEAD_CLICK_FIREWORK_ENABLED))),
            group("ClickParticles", Material.PINK_STAINED_GLASS_PANE,
                    SettingEntry.of(HEAD_CLICK_PARTICLES_ENABLED, Material.BLAZE_POWDER, toggle()).detailsHiddenWhen(c -> !c.on(HEAD_CLICK_PARTICLES_ENABLED)),
                    SettingEntry.of(HEAD_CLICK_PARTICLES_TYPE, Material.NETHER_STAR, particle()).when(c -> c.on(HEAD_CLICK_PARTICLES_ENABLED)),
                    SettingEntry.of(HEAD_CLICK_PARTICLES_AMOUNT, Material.SUGAR, integer(1, 10, 1, 500)).when(c -> c.on(HEAD_CLICK_PARTICLES_ENABLED)),
                    SettingEntry.of(HEAD_CLICK_PARTICLES_COLORS, Material.PINK_DYE, rgbList()).when(c -> c.on(HEAD_CLICK_PARTICLES_ENABLED))),
            group("PushBack", Material.GRAY_STAINED_GLASS_PANE,
                    SettingEntry.of(HEAD_CLICK_PUSH_BACK_ENABLED, Material.PISTON, toggle()).detailsHiddenWhen(c -> !c.on(HEAD_CLICK_PUSH_BACK_ENABLED)),
                    SettingEntry.of(HEAD_CLICK_PUSH_BACK_POWER, Material.STICKY_PISTON, decimal(0.1, 0.5, 0, 5)).when(c -> c.on(HEAD_CLICK_PUSH_BACK_ENABLED))))),
    REWARDS("Rewards", Material.DIAMOND, List.of(
            group("Commands", Material.LIME_STAINED_GLASS_PANE,
                    SettingEntry.of(HEAD_CLICK_COMMANDS, Material.COMMAND_BLOCK, lines()).placeholders("Found"),
                    SettingEntry.of(HEAD_CLICK_RANDOMIZE_COMMANDS, Material.COMPARATOR, toggle()),
                    SettingEntry.of(HEAD_CLICK_SLOTS_REQUIRED, Material.CHEST, integer(1, 9, -1, 36))),
            group("Tiers", Material.PURPLE_STAINED_GLASS_PANE,
                    SettingEntry.of(TIERED_REWARDS, Material.EXPERIENCE_BOTTLE, tiers()).detailsHiddenWhen(c -> c.config().get(TIERED_REWARDS) == null || c.config().get(TIERED_REWARDS).isEmpty()),
                    SettingEntry.of(PREVENT_COMMANDS_ON_TIER, Material.BARRIER, toggle()).when(c -> c.config().get(TIERED_REWARDS) != null && !c.config().get(TIERED_REWARDS).isEmpty()),
                    SettingEntry.of(PREVENT_MESSAGES_ON_TIER, Material.STRUCTURE_VOID, toggle()).when(c -> c.config().get(TIERED_REWARDS) != null && !c.config().get(TIERED_REWARDS).isEmpty())))),
    DISPLAY("Display", Material.ITEM_FRAME, List.of(
            group("Rendering", Material.LIGHT_BLUE_STAINED_GLASS_PANE,
                    SettingEntry.of(RENDERING_MODE, Material.GRASS_BLOCK, renderMode()).detailsHiddenWhen(c -> !c.floating()),
                    SettingEntry.of(RENDERING_SCALE, Material.SLIME_BALL, decimal(0.1, 0.5, 0.1, 5)).when(SettingContext::floating),
                    SettingEntry.of(RENDERING_GLOW, Material.GLOW_INK_SAC, toggle()).when(SettingContext::floating),
                    SettingEntry.of(RENDERING_REVEAL_DISTANCE, Material.ENDER_EYE, integer(1, 5, 0, 64)).when(SettingContext::floating),
                    SettingEntry.of(HIDE_FOUND_HEADS, Material.GLASS, toggle()).lockedWhen(SettingContext::forcedHiding, "Gui.SettingForcedHiding")),
            group("Spin", Material.CYAN_STAINED_GLASS_PANE,
                    SettingEntry.of(SPIN_ENABLED, Material.COMPASS, toggle()).detailsHiddenWhen(c -> !c.on(SPIN_ENABLED)),
                    SettingEntry.of(SPIN_SPEED, Material.CLOCK, integer(1, 10, 1, 200)).when(c -> c.on(SPIN_ENABLED)),
                    SettingEntry.of(SPIN_LINKED, Material.LEAD, toggle()).when(c -> c.on(SPIN_ENABLED))),
            group("Holograms", Material.WHITE_STAINED_GLASS_PANE,
                    SettingEntry.of(HOLOGRAMS_ENABLED, Material.ARMOR_STAND, toggle()).detailsHiddenWhen(c -> !c.hologramsOn()).showing(HuntConfig::isHologramsEnabled)
                            .when(c -> c.hologramType() == EnumTypeHologram.ADVANCED),
                    SettingEntry.of(HOLOGRAMS_FOUND_ENABLED, Material.LIME_BANNER, toggle()).detailsHiddenWhen(c -> !c.on(HOLOGRAMS_FOUND_ENABLED)).when(c -> c.hologramType() != EnumTypeHologram.ADVANCED),
                    SettingEntry.of(HOLOGRAMS_FOUND_LINES, Material.LIME_DYE, lines()).when(c -> c.hologramType() != EnumTypeHologram.ADVANCED && c.on(HOLOGRAMS_FOUND_ENABLED)),
                    SettingEntry.of(HOLOGRAMS_NOT_FOUND_ENABLED, Material.RED_BANNER, toggle()).detailsHiddenWhen(c -> !c.on(HOLOGRAMS_NOT_FOUND_ENABLED)).when(c -> c.hologramType() != EnumTypeHologram.ADVANCED),
                    SettingEntry.of(HOLOGRAMS_NOT_FOUND_LINES, Material.RED_DYE, lines()).when(c -> c.hologramType() != EnumTypeHologram.ADVANCED && c.on(HOLOGRAMS_NOT_FOUND_ENABLED)),
                    SettingEntry.of(HOLOGRAMS_ADVANCED_LINES, Material.WRITABLE_BOOK, lines()).placeholders("Advanced").when(c -> c.hologramType() == EnumTypeHologram.ADVANCED && c.hologramsOn()),
                    SettingEntry.of(HOLOGRAMS_ADVANCED_FOUND, Material.LIME_CONCRETE, text()).when(c -> c.hologramType() == EnumTypeHologram.ADVANCED && c.hologramsOn()),
                    SettingEntry.of(HOLOGRAMS_ADVANCED_NOT_FOUND, Material.RED_CONCRETE, text()).when(c -> c.hologramType() == EnumTypeHologram.ADVANCED && c.hologramsOn())),
            group("Particles", Material.PINK_STAINED_GLASS_PANE,
                    SettingEntry.of(PARTICLES_FOUND_ENABLED, Material.LIME_CANDLE, toggle()).detailsHiddenWhen(c -> !c.on(PARTICLES_FOUND_ENABLED)),
                    SettingEntry.of(PARTICLES_FOUND_TYPE, Material.NETHER_STAR, particle()).when(c -> c.on(PARTICLES_FOUND_ENABLED)),
                    SettingEntry.of(PARTICLES_FOUND_AMOUNT, Material.SUGAR, integer(1, 10, 1, 500)).when(c -> c.on(PARTICLES_FOUND_ENABLED)),
                    SettingEntry.of(PARTICLES_FOUND_COLORS, Material.LIME_DYE, rgbList()).when(c -> c.on(PARTICLES_FOUND_ENABLED)),
                    SettingEntry.of(PARTICLES_NOT_FOUND_ENABLED, Material.RED_CANDLE, toggle()).detailsHiddenWhen(c -> !c.on(PARTICLES_NOT_FOUND_ENABLED)),
                    SettingEntry.of(PARTICLES_NOT_FOUND_TYPE, Material.NETHER_STAR, particle()).when(c -> c.on(PARTICLES_NOT_FOUND_ENABLED)),
                    SettingEntry.of(PARTICLES_NOT_FOUND_AMOUNT, Material.SUGAR, integer(1, 10, 1, 500)).when(c -> c.on(PARTICLES_NOT_FOUND_ENABLED)),
                    SettingEntry.of(PARTICLES_NOT_FOUND_COLORS, Material.RED_DYE, rgbList()).when(c -> c.on(PARTICLES_NOT_FOUND_ENABLED))),
            group("ProgressBar", Material.YELLOW_STAINED_GLASS_PANE,
                    SettingEntry.of(PROGRESS_BAR_BARS, Material.EXPERIENCE_BOTTLE, integer(1, 10, 1, 100)),
                    SettingEntry.of(PROGRESS_BAR_SYMBOL, Material.OAK_SIGN, text()),
                    SettingEntry.of(PROGRESS_BAR_COMPLETED_COLOR, Material.LIME_WOOL, text()),
                    SettingEntry.of(PROGRESS_BAR_NOT_COMPLETED_COLOR, Material.GRAY_WOOL, text())))),
    HINTS("Hints", Material.SPYGLASS, List.of(
            group("HintTrigger", Material.YELLOW_STAINED_GLASS_PANE,
                    SettingEntry.of(HINT_ENABLED, Material.SPYGLASS, toggle()).detailsHiddenWhen(c -> !c.on(HINT_ENABLED)),
                    SettingEntry.of(HINT_DISTANCE, Material.COMPASS, integer(1, 5, 1, 128)).when(c -> c.on(HINT_ENABLED)),
                    SettingEntry.of(HINT_FREQUENCY, Material.CLOCK, integer(1, 10, 1, 600)).when(c -> c.on(HINT_ENABLED)),
                    SettingEntry.of(HINT_MODE, Material.BELL, choice(HintMode.values())).when(c -> c.on(HINT_ENABLED))),
            group("HintOutput", Material.LIGHT_BLUE_STAINED_GLASS_PANE,
                    SettingEntry.of(HINT_MESSAGE, Material.PAPER, text()).placeholders("Hint").when(c -> c.hintMode(HintMode.SOUND)),
                    SettingEntry.of(HINT_SOUND, Material.NOTE_BLOCK, parsed(input -> XSound.of(input).orElse(null), sound -> sound == null ? "" : sound.name(), "Gui.SettingSoundRequiredPrompt")).when(c -> c.hintMode(HintMode.ACTIONBAR)),
                    SettingEntry.of(HINT_SOUND_VOLUME, Material.JUKEBOX, integer(1, 10, 0, 100)).when(c -> c.hintMode(HintMode.ACTIONBAR)))));

    public record Group(String key, Material pane, List<SettingEntry<?>> entries) {
        public String nameKey() {
            return "Gui.HuntSettingsGroup." + key + ".Name";
        }

        public String loreKey() {
            return "Gui.HuntSettingsGroup." + key + ".Lore";
        }
    }

    private static Group group(String key, Material pane, SettingEntry<?>... entries) {
        return new Group(key, pane, List.of(entries));
    }

    private final String key;
    private final Material icon;
    private final List<Group> groups;

    HuntSettingsPage(String key, Material icon, List<Group> groups) {
        this.key = key;
        this.icon = icon;
        this.groups = groups;
    }

    public List<Group> groups() {
        return groups;
    }

    public String titleKey() {
        return "Gui.HuntSettingsPage." + key + ".Title";
    }

    public String nameKey() {
        return "Gui.HuntSettingsPage." + key + ".Name";
    }

    public String loreKey() {
        return "Gui.HuntSettingsPage." + key + ".Lore";
    }

    public Material icon() {
        return icon;
    }

    public List<SettingEntry<?>> entries() {
        return groups.stream().flatMap(group -> group.entries().stream()).toList();
    }

    static List<Color> colors(String input) {
        var colors = new ArrayList<Color>();
        for (String rgb : input.trim().split("\\s+")) {
            var parts = rgb.split(",");
            if (parts.length != 3) {
                return null;
            }
            try {
                colors.add(Color.fromRGB(Integer.parseInt(parts[0].trim()), Integer.parseInt(parts[1].trim()),
                        Integer.parseInt(parts[2].trim())));
            } catch (IllegalArgumentException e) {
                return null;
            }
        }
        return colors;
    }

    static String colorsText(List<Color> colors) {
        return colors.stream().map(color -> color.getRed() + "," + color.getGreen() + "," + color.getBlue())
                .collect(Collectors.joining(" "));
    }
}
