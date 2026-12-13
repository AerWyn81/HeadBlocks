package fr.aerwyn81.headblocks.services.gui.types;

import fr.aerwyn81.headblocks.ServiceRegistry;
import fr.aerwyn81.headblocks.data.Melody;
import fr.aerwyn81.headblocks.data.hunt.HuntSettings;
import fr.aerwyn81.headblocks.utils.bukkit.ItemBuilder;
import fr.aerwyn81.headblocks.utils.gui.HBMenu;
import fr.aerwyn81.headblocks.utils.gui.ItemGUI;
import fr.aerwyn81.headblocks.utils.gui.pagination.HBPaginationButtonType;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;
import java.util.stream.IntStream;

public class HuntSettingsGui {
    private static final String VALUE = "%value%";

    private record Session(HuntSettings settings, Melody melody, Consumer<HuntSettings> onValidate,
                           Consumer<Player> onCancel) {
        Session with(HuntSettings updated) {
            return new Session(updated, melody, onValidate, onCancel);
        }
    }

    private final ServiceRegistry registry;
    private final ConcurrentHashMap<UUID, Session> sessions = new ConcurrentHashMap<>();

    public HuntSettingsGui(ServiceRegistry registry) {
        this.registry = registry;
    }

    public void open(Player player, HuntSettings current, Melody melody,
                     Consumer<HuntSettings> onValidate, Consumer<Player> onCancel) {
        sessions.put(player.getUniqueId(), new Session(current, melody, onValidate, onCancel));
        build(player);
    }

    public void clearState(UUID playerUuid) {
        sessions.remove(playerUuid);
    }

    static int step(ClickType click, int small, int large) {
        int amount = click.isShiftClick() ? large : small;
        return click.isRightClick() ? -amount : amount;
    }

    static double speedStep(ClickType click) {
        double amount = click.isShiftClick() ? 0.05 : 0.25;
        return click.isRightClick() ? -amount : amount;
    }

    private void build(Player player) {
        var session = sessions.get(player.getUniqueId());
        if (session == null) {
            return;
        }
        var settings = session.settings();
        var language = registry.getLanguageService();

        var menu = new HBMenu(registry.getPluginProvider().getJavaPlugin(), registry.getGuiService(),
                language.message("Gui.HuntSettingsTitle"), false, 4);
        IntStream.range(0, 36).forEach(index -> menu.setItem(0, index,
                new ItemGUI(new ItemBuilder(Material.GRAY_STAINED_GLASS_PANE).setName("§7").toItemStack())));

        menu.setItem(0, 10, item(settings.spin() ? Material.LIME_DYE : Material.GRAY_DYE, "Gui.HuntSettingsSpin",
                "Gui.HuntSettingsSpinLore", language.message(settings.spin() ? "Gui.BehaviorEnabled" : "Gui.BehaviorDisabled"))
                .addOnClickEvent(event -> update(event, current -> current.withSpin(!current.spin()))));

        menu.setItem(0, 12, item(Material.ENDER_EYE, "Gui.HuntSettingsReveal", "Gui.HuntSettingsRevealLore",
                settings.revealDistance() == 0 ? language.message("Gui.HuntSettingsAlways") : blocks(settings.revealDistance()))
                .addOnClickEvent(event -> update(event, current ->
                        current.withRevealDistance(current.revealDistance() + step(event.getClick(), 1, 5)))));

        menu.setItem(0, 14, item(Material.COMPASS, "Gui.HuntSettingsHint", "Gui.HuntSettingsHintLore",
                settings.hintDistance() == 0 ? language.message("Gui.HuntSettingsOff") : blocks(settings.hintDistance()))
                .addOnClickEvent(event -> update(event, current ->
                        current.withHintDistance(current.hintDistance() + step(event.getClick(), 1, 5)))));

        menu.setItem(0, 16, item(Material.NOTE_BLOCK, "Gui.HuntSettingsMelody", "Gui.HuntSettingsMelodyLore",
                "x" + settings.melodySpeed())
                .addOnClickEvent(event -> {
                    if (event.getClick() == ClickType.DROP) {
                        session.melody().withSpeed(settings.melodySpeed()).play(player, registry.getScheduler());
                        return;
                    }
                    update(event, current -> current.withMelodySpeed(current.melodySpeed() + speedStep(event.getClick())));
                }));

        menu.setItem(0, 31, new ItemGUI(new ItemBuilder(Material.DIAMOND)
                .setName(language.message("Gui.HuntSettingsValidate"))
                .toItemStack(), true)
                .addOnClickEvent(event -> {
                    var done = sessions.remove(player.getUniqueId());
                    if (done != null) {
                        done.onValidate().accept(done.settings());
                    }
                }));

        menu.setPaginationButtonBuilder((type, inventory) -> {
            if (type != HBPaginationButtonType.CLOSE_BUTTON) {
                return null;
            }
            return new ItemGUI(registry.getConfigService().guiBackIcon()
                    .setName(language.message("Gui.Back"))
                    .setLore(language.messageList("Gui.BackLore"))
                    .toItemStack())
                    .addOnClickEvent(event -> {
                        var cancelled = sessions.remove(player.getUniqueId());
                        if (cancelled != null) {
                            cancelled.onCancel().accept(player);
                        }
                    });
        });

        player.openInventory(menu.getInventory());
    }

    private String blocks(int distance) {
        return registry.getLanguageService().message("Gui.HuntSettingsBlocks").replace(VALUE, String.valueOf(distance));
    }

    private ItemGUI item(Material material, String nameKey, String loreKey, String value) {
        List<String> lore = registry.getLanguageService().messageList(loreKey).stream()
                .map(line -> line.replace(VALUE, value))
                .toList();
        return new ItemGUI(new ItemBuilder(material)
                .setName(registry.getLanguageService().message(nameKey))
                .setLore(lore)
                .toItemStack(), true);
    }

    private void update(InventoryClickEvent event, UnaryOperator<HuntSettings> change) {
        var player = (Player) event.getWhoClicked();
        sessions.computeIfPresent(player.getUniqueId(), (uuid, session) -> session.with(change.apply(session.settings())));
        build(player);
    }
}
