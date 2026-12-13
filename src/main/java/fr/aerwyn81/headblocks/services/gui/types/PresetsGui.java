package fr.aerwyn81.headblocks.services.gui.types;

import fr.aerwyn81.headblocks.ServiceRegistry;
import fr.aerwyn81.headblocks.data.hunt.HuntPreset;
import fr.aerwyn81.headblocks.utils.bukkit.ItemBuilder;
import fr.aerwyn81.headblocks.utils.gui.HBMenu;
import fr.aerwyn81.headblocks.utils.gui.ItemGUI;
import fr.aerwyn81.headblocks.utils.gui.pagination.HBPaginationButtonType;
import fr.aerwyn81.headblocks.utils.message.MessageUtils;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Collectors;

public class PresetsGui {
    private final ServiceRegistry registry;

    public PresetsGui(ServiceRegistry registry) {
        this.registry = registry;
    }

    private static final Map<String, String> BEHAVIOR_NAMES = Map.of(
            "ordered", "Gui.BehaviorOrderedName",
            "scheduled", "Gui.BehaviorScheduledName",
            "timed", "Gui.BehaviorTimedName",
            "spawn", "Gui.BehaviorSpawnName");

    List<String> loreOf(HuntPreset preset) {
        var language = registry.getLanguageService();
        var lore = new ArrayList<String>();
        lore.add("");

        var description = preset.description();
        for (int index = 0; index < description.size(); index++) {
            var line = MessageUtils.colorize(description.get(index));
            lore.add(index == 0 ? "§f" + line : "§8• §7" + line);
        }

        var behaviors = preset.behaviors().stream()
                .map(id -> BEHAVIOR_NAMES.containsKey(id) ? language.message(BEHAVIOR_NAMES.get(id)) : "§e" + id)
                .collect(Collectors.joining("§7, "));
        lore.add("");
        lore.add(language.message("Gui.PresetBehaviors")
                .replace("%behaviors%", behaviors.isEmpty() ? language.message("Gui.PresetNoBehavior") : behaviors));

        lore.addAll(language.messageList("Gui.PresetLore"));
        return lore;
    }

    public void open(Player player, Consumer<String> onSelect, Consumer<Player> onCancel) {
        var language = registry.getLanguageService();
        var presets = registry.getHuntConfigService().presets();
        var rows = Math.max(1, Math.min(5, (presets.size() + 8) / 9));

        var menu = new HBMenu(registry.getPluginProvider().getJavaPlugin(), registry.getGuiService(),
                language.message("Gui.PresetsTitle"), false, rows);

        for (int index = 0; index < presets.size() && index < rows * 9; index++) {
            var preset = presets.get(index);
            var icon = Material.matchMaterial(preset.icon());
            menu.setItem(0, index, new ItemGUI(new ItemBuilder(icon == null || !icon.isItem() ? Material.PAPER : icon)
                    .setName(language.message("Gui.PresetName").replace("%preset%", preset.displayName()))
                    .setLore(loreOf(preset))
                    .toItemStack(), true)
                    .addOnClickEvent(event -> onSelect.accept(preset.name())));
        }

        menu.setPaginationButtonBuilder((type, inventory) -> {
            if (type != HBPaginationButtonType.CLOSE_BUTTON) {
                return null;
            }
            return new ItemGUI(registry.getConfigService().guiBackIcon()
                    .setName(language.message("Gui.Back"))
                    .setLore(language.messageList("Gui.BackLore"))
                    .toItemStack())
                    .addOnClickEvent(event -> onCancel.accept(player));
        });

        player.openInventory(menu.getInventory());
    }
}
