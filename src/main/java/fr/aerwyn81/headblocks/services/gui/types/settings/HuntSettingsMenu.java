package fr.aerwyn81.headblocks.services.gui.types.settings;

import fr.aerwyn81.headblocks.ServiceRegistry;
import fr.aerwyn81.headblocks.data.hunt.HBHunt;
import fr.aerwyn81.headblocks.data.hunt.setting.HuntSetting;
import fr.aerwyn81.headblocks.services.HuntEditEffects;
import fr.aerwyn81.headblocks.services.LanguageService;
import fr.aerwyn81.headblocks.utils.bukkit.ItemBuilder;
import fr.aerwyn81.headblocks.utils.gui.HBMenu;
import fr.aerwyn81.headblocks.utils.gui.ItemGUI;
import fr.aerwyn81.headblocks.utils.gui.pagination.HBPaginationButtonType;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.IntStream;

public class HuntSettingsMenu {
    private record VisibleGroup(HuntSettingsPage.Group group, List<SettingEntry<?>> entries) {
    }

    private static final String VALUE = "%value%";
    private static final int ROWS = 5;

    private final ServiceRegistry registry;
    private final HuntEditEffects effects;

    public HuntSettingsMenu(ServiceRegistry registry) {
        this.registry = registry;
        this.effects = new HuntEditEffects(registry);
    }

    public SettingsTarget forHunt(String huntId) {
        return new SettingsTarget() {
            public HBHunt hunt() {
                return registry.getHuntService().getHuntById(huntId);
            }

            public String huntId() {
                return huntId;
            }

            public boolean draft() {
                return false;
            }

            public void saved(HuntSetting<?> setting) {
                var hunt = hunt();
                registry.getHuntConfigService().saveHunt(hunt);
                registry.getStorageService().incrementHuntVersion();
                effects.apply(hunt, setting);
            }

            public void back(Player player) {
                registry.getGuiService().getHuntEditGui().open(player, huntId);
            }
        };
    }

    public SettingsTarget forDraft(HBHunt draft, Consumer<Player> onDone) {
        var menu = this;
        return new SettingsTarget() {
            public HBHunt hunt() {
                return draft;
            }

            public String huntId() {
                return draft.getId();
            }

            public boolean draft() {
                return true;
            }

            public void saved(HuntSetting<?> setting) {
            }

            public void back(Player player) {
                menu.openPages(player, this, onDone);
            }
        };
    }

    public void openPages(Player player, SettingsTarget target, Consumer<Player> onBack) {
        var language = registry.getLanguageService();
        var menu = new HBMenu(registry.getPluginProvider().getJavaPlugin(), registry.getGuiService(),
                language.message("Gui.HuntSettingsTitle"), false, 3);
        IntStream.range(0, 27).forEach(index -> menu.setItem(0, index,
                new ItemGUI(new ItemBuilder(Material.GRAY_STAINED_GLASS_PANE).setName("§7").toItemStack())));

        int[] slots = {10, 12, 14, 16};
        var pages = HuntSettingsPage.values();
        for (int i = 0; i < pages.length; i++) {
            var page = pages[i];
            menu.setItem(0, slots[i], new ItemGUI(new ItemBuilder(page.icon())
                    .setName(language.message(page.nameKey()))
                    .setLore(language.messageList(page.loreKey()))
                    .hideDetails()
                    .toItemStack(), true)
                    .addOnClickEvent(event -> open(player, target, page)));
        }

        menu.setPaginationButtonBuilder((type, inventory) -> type == HBPaginationButtonType.BACK_BUTTON
                ? backButton(event -> onBack.accept(player))
                : null);

        player.openInventory(menu.getInventory());
    }

    public void open(Player player, SettingsTarget target, HuntSettingsPage page) {
        var hunt = target.hunt();
        if (hunt == null) {
            refuseGone(player, target.huntId());
            return;
        }
        var language = registry.getLanguageService();
        var context = new SettingContext(hunt, registry.getHologramService().effectiveType());

        var groups = page.groups().stream()
                .map(group -> new VisibleGroup(group, group.entries().stream().filter(entry -> entry.shown().test(context)).toList()))
                .filter(group -> !group.entries().isEmpty())
                .limit(ROWS)
                .toList();
        int rows = Math.min(ROWS, groups.size() + 1);

        var menu = new HBMenu(registry.getPluginProvider().getJavaPlugin(), registry.getGuiService(),
                language.message(page.titleKey()), false, rows);
        IntStream.range(0, rows * 9).forEach(index -> menu.setItem(0, index,
                new ItemGUI(new ItemBuilder(Material.GRAY_STAINED_GLASS_PANE).setName("§7").toItemStack())));

        for (int row = 0; row < groups.size(); row++) {
            var group = groups.get(row);
            menu.setItem(0, row * 9, new ItemGUI(new ItemBuilder(group.group().pane())
                    .setName(language.message(group.group().nameKey()))
                    .setLore(language.messageList(group.group().loreKey()))
                    .toItemStack()));
            for (int col = 0; col < group.entries().size() && col < 8; col++) {
                menu.setItem(0, row * 9 + col + 1, item(player, target, context, page, group.entries().get(col)));
            }
        }

        menu.setPaginationButtonBuilder((type, inventory) -> type == HBPaginationButtonType.BACK_BUTTON
                ? backButton(event -> target.back(player))
                : null);

        player.openInventory(menu.getInventory());
    }

    private ItemGUI backButton(Consumer<InventoryClickEvent> onClick) {
        var language = registry.getLanguageService();
        return new ItemGUI(registry.getConfigService().guiBackIcon()
                .setName(language.message("Gui.Back"))
                .setLore(language.messageList("Gui.BackLore"))
                .toItemStack())
                .addOnClickEvent(onClick);
    }

    private <T> ItemGUI item(Player player, SettingsTarget target, SettingContext context, HuntSettingsPage page,
                             SettingEntry<T> entry) {
        var language = registry.getLanguageService();
        var hunt = context.hunt();
        var config = hunt.getConfig();
        T current = entry.effective().apply(config);
        boolean overridden = config.isOverridden(entry.setting());
        boolean locked = entry.locked().test(context);

        List<String> lore = new ArrayList<>(language.messageList(entry.loreKey()));
        lore.add("");
        lore.addAll(valueLines(language, entry.editor().display(current, language)));
        if (locked) {
            lore.add(language.message(entry.lockedKey()));
        } else {
            lore.add(language.message(overridden ? "Gui.SettingOverridden" : "Gui.SettingInherited"));
        }
        if (entry.hidesDetails().test(context)) {
            lore.add("");
            lore.add(language.message("Gui.SettingRevealsMore"));
        }
        if (!locked) {
            lore.add("");
            lore.addAll(entry.editor().controls(language));
            if (overridden) {
                lore.addAll(language.messageList("Gui.SettingResetControls"));
            }
        }

        var name = language.message(entry.nameKey());
        var item = new ItemGUI(new ItemBuilder(entry.icon())
                .setName(name)
                .setLore(lore)
                .hideDetails()
                .glow(overridden && !locked)
                .toItemStack(), true);
        if (locked) {
            return item;
        }

        return item.addOnClickEvent(event -> {
            Runnable reopen = () -> open(player, target, page);
            var click = new SettingClick<>(registry, player, target.huntId(), target.draft(), event.getClick(), current,
                    updated -> apply(player, target, entry.setting(), updated, reopen),
                    updated -> apply(player, target, entry.setting(), updated, () -> {
                    }),
                    reopen,
                    entry.placeholdersKey() != null ? language.messageList(entry.placeholdersKey()) : List.of());
            if (event.getClick() == ClickType.DROP || event.getClick() == ClickType.CONTROL_DROP) {
                if (overridden) {
                    entry.editor().onReset(click, () -> apply(player, target, entry.setting(), null, reopen));
                }
                return;
            }
            entry.editor().onClick(click);
        });
    }

    <T> void apply(Player player, SettingsTarget target, HuntSetting<T> setting, T value, Runnable reopen) {
        var hunt = target.hunt();
        if (hunt == null) {
            refuseGone(player, target.huntId());
            return;
        }

        hunt.getConfig().set(setting, value);
        target.saved(setting);
        reopen.run();
    }

    public static List<String> valueLines(LanguageService language, String display) {
        var parts = display.split("\n");
        var lines = new ArrayList<String>();
        lines.add(language.message("Gui.SettingValue").replace(VALUE, parts[0]));
        lines.addAll(Arrays.asList(parts).subList(1, parts.length));
        return lines;
    }

    private void refuseGone(Player player, String huntId) {
        player.closeInventory();
        player.sendMessage(registry.getLanguageService().message("Messages.HuntEditGone").replace("%hunt%", huntId));
    }
}
