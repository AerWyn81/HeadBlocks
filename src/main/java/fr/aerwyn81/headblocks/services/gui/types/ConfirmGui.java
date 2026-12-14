package fr.aerwyn81.headblocks.services.gui.types;

import fr.aerwyn81.headblocks.ServiceRegistry;
import fr.aerwyn81.headblocks.utils.bukkit.ItemBuilder;
import fr.aerwyn81.headblocks.utils.gui.HBMenu;
import fr.aerwyn81.headblocks.utils.gui.ItemGUI;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.function.Consumer;
import java.util.stream.IntStream;

public class ConfirmGui {
    private final ServiceRegistry registry;

    public ConfirmGui(ServiceRegistry registry) {
        this.registry = registry;
    }

    public void open(Player player, String question, List<String> consequences,
                     Consumer<Player> onConfirm, Consumer<Player> onCancel) {
        var language = registry.getLanguageService();
        var menu = new HBMenu(registry.getPluginProvider().getJavaPlugin(), registry.getGuiService(),
                language.message("Gui.ConfirmTitle"), false, 3);
        IntStream.range(0, 27).forEach(index -> menu.setItem(0, index,
                new ItemGUI(new ItemBuilder(Material.GRAY_STAINED_GLASS_PANE).setName("§7").toItemStack())));

        menu.setItem(0, 11, new ItemGUI(new ItemBuilder(Material.LIME_CONCRETE)
                .setName(language.message("Gui.ConfirmYes"))
                .setLore(consequences)
                .toItemStack(), true)
                .addOnClickEvent(event -> onConfirm.accept(player)));

        menu.setItem(0, 13, new ItemGUI(new ItemBuilder(Material.PAPER)
                .setName(question)
                .setLore(consequences)
                .toItemStack()));

        menu.setItem(0, 15, new ItemGUI(new ItemBuilder(Material.RED_CONCRETE)
                .setName(language.message("Gui.ConfirmNo"))
                .toItemStack(), true)
                .addOnClickEvent(event -> onCancel.accept(player)));

        player.openInventory(menu.getInventory());
    }
}
