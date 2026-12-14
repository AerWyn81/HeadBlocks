package fr.aerwyn81.headblocks.services.gui.types;

import fr.aerwyn81.headblocks.ServiceRegistry;
import fr.aerwyn81.headblocks.data.hunt.HuntState;
import fr.aerwyn81.headblocks.services.gui.types.settings.SettingEditors;
import fr.aerwyn81.headblocks.utils.bukkit.ItemBuilder;
import fr.aerwyn81.headblocks.utils.gui.HBMenu;
import fr.aerwyn81.headblocks.utils.gui.ItemGUI;
import fr.aerwyn81.headblocks.utils.gui.pagination.HBPaginationButtonType;
import fr.aerwyn81.headblocks.utils.message.MessageUtils;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;
import java.util.stream.IntStream;

public class HuntIdentityGui {
    private static final String VALUE = "%value%";

    public record Identity(String displayName, String icon, int priority, HuntState state) {
        public Identity withDisplayName(String value) {
            return new Identity(value, icon, priority, state);
        }

        public Identity withIcon(String value) {
            return new Identity(displayName, value, priority, state);
        }

        public Identity withPriority(int value) {
            return new Identity(displayName, icon, Math.max(0, value), state);
        }

        public Identity toggled() {
            return new Identity(displayName, icon, priority,
                    state == HuntState.ACTIVE ? HuntState.INACTIVE : HuntState.ACTIVE);
        }

        public Material iconMaterial() {
            var material = Material.matchMaterial(icon);
            return material == null || !material.isItem() ? Material.PLAYER_HEAD : material;
        }
    }

    private record Session(Identity identity, Consumer<Identity> onChange, Consumer<Player> onBack) {
    }

    private final ServiceRegistry registry;
    private final ConcurrentHashMap<UUID, Session> sessions = new ConcurrentHashMap<>();

    public HuntIdentityGui(ServiceRegistry registry) {
        this.registry = registry;
    }

    public void open(Player player, Identity current, Consumer<Identity> onChange, Consumer<Player> onBack) {
        sessions.put(player.getUniqueId(), new Session(current, onChange, onBack));
        build(player);
    }

    public void clearState(UUID playerUuid) {
        sessions.remove(playerUuid);
    }

    private void build(Player player) {
        var session = sessions.get(player.getUniqueId());
        if (session == null) {
            return;
        }
        var identity = session.identity();
        var language = registry.getLanguageService();

        var menu = new HBMenu(registry.getPluginProvider().getJavaPlugin(), registry.getGuiService(),
                language.message("Gui.HuntIdentityTitle"), false, 3);
        IntStream.range(0, 27).forEach(index -> menu.setItem(0, index,
                new ItemGUI(new ItemBuilder(Material.GRAY_STAINED_GLASS_PANE).setName("§7").toItemStack())));

        menu.setItem(0, 10, item(Material.NAME_TAG, "Gui.HuntIdentityName", "Gui.HuntIdentityNameLore",
                MessageUtils.colorize(identity.displayName()))
                .addOnClickEvent(event -> promptDisplayName(player)));

        menu.setItem(0, 12, item(identity.iconMaterial(), "Gui.HuntIdentityIcon", "Gui.HuntIdentityIconLore",
                identity.iconMaterial().name())
                .addOnClickEvent(event -> {
                    var held = player.getInventory().getItemInMainHand().getType();
                    if (held.isAir()) {
                        player.sendMessage(language.message("Gui.HuntIdentityIconEmpty"));
                        return;
                    }
                    update(event, current -> current.withIcon(held.name()));
                }));

        menu.setItem(0, 14, item(Material.ANVIL, "Gui.HuntIdentityPriority", "Gui.HuntIdentityPriorityLore",
                String.valueOf(identity.priority()))
                .addOnClickEvent(event -> update(event, current ->
                        current.withPriority(current.priority() + SettingEditors.step(event.getClick(), 1, 10)))));

        boolean active = identity.state() == HuntState.ACTIVE;
        menu.setItem(0, 16, item(active ? Material.LIME_DYE : Material.GRAY_DYE, "Gui.HuntIdentityState",
                "Gui.HuntIdentityStateLore", identity.state().getLocalizedName(language))
                .addOnClickEvent(event -> update(event, Identity::toggled)));

        menu.setPaginationButtonBuilder((type, inventory) -> {
            if (type != HBPaginationButtonType.CLOSE_BUTTON) {
                return null;
            }
            return new ItemGUI(registry.getConfigService().guiBackIcon()
                    .setName(language.message("Gui.Back"))
                    .setLore(language.messageList("Gui.BackLore"))
                    .toItemStack())
                    .addOnClickEvent(event -> {
                        var done = sessions.remove(player.getUniqueId());
                        if (done != null) {
                            done.onBack().accept(player);
                        }
                    });
        });

        player.openInventory(menu.getInventory());
    }

    private void promptDisplayName(Player player) {
        var language = registry.getLanguageService();
        registry.getChatPromptService().prompt(player, language.message("Gui.HuntIdentityNamePrompt"),
                input -> change(player, identity -> identity.withDisplayName(input)),
                this::build);
    }

    private ItemGUI item(Material material, String nameKey, String loreKey, String value) {
        var language = registry.getLanguageService();
        var lore = new java.util.ArrayList<>(language.messageList(loreKey));
        int controls = lore.lastIndexOf("");
        lore.add(Math.max(controls, 0), language.message("Gui.SettingValue").replace(VALUE, value));
        return new ItemGUI(new ItemBuilder(material)
                .setName(language.message(nameKey))
                .setLore(lore)
                .hideDetails()
                .toItemStack(), true);
    }

    private void update(InventoryClickEvent event, UnaryOperator<Identity> edit) {
        change((Player) event.getWhoClicked(), edit);
    }

    private void change(Player player, UnaryOperator<Identity> edit) {
        var session = sessions.get(player.getUniqueId());
        if (session != null) {
            session.onChange().accept(edit.apply(session.identity()));
        }
    }
}
