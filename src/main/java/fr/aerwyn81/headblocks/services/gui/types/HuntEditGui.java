package fr.aerwyn81.headblocks.services.gui.types;

import fr.aerwyn81.headblocks.ServiceRegistry;
import fr.aerwyn81.headblocks.data.hunt.HBHunt;
import fr.aerwyn81.headblocks.data.hunt.behavior.SpawnBehavior;
import fr.aerwyn81.headblocks.data.hunt.requirement.RequirementSet;
import fr.aerwyn81.headblocks.services.gui.types.settings.HuntSettingsPage;
import fr.aerwyn81.headblocks.utils.bukkit.ItemBuilder;
import fr.aerwyn81.headblocks.utils.gui.HBMenu;
import fr.aerwyn81.headblocks.utils.gui.ItemGUI;
import fr.aerwyn81.headblocks.utils.gui.pagination.HBPaginationButtonType;
import fr.aerwyn81.headblocks.utils.internal.InternalException;
import fr.aerwyn81.headblocks.utils.message.MessageUtils;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.stream.IntStream;

public class HuntEditGui {
    private static final String HUNT = "%hunt%";
    private static final String DISPLAY_NAME = "%displayName%";

    private final ServiceRegistry registry;

    public HuntEditGui(ServiceRegistry registry) {
        this.registry = registry;
    }

    public void open(Player player, String huntId) {
        var hunt = registry.getHuntService().getHuntById(huntId);
        if (hunt == null) {
            refuseGone(registry, player, huntId);
            return;
        }
        var language = registry.getLanguageService();

        var menu = new HBMenu(registry.getPluginProvider().getJavaPlugin(), registry.getGuiService(),
                language.message("Gui.HuntEditTitle").replace(DISPLAY_NAME, MessageUtils.colorize(hunt.getDisplayName())),
                false, 3);
        IntStream.range(0, 27).forEach(index -> menu.setItem(0, index,
                new ItemGUI(new ItemBuilder(Material.GRAY_STAINED_GLASS_PANE).setName("§7").toItemStack())));

        menu.setItem(0, 4, new ItemGUI(new ItemBuilder(hunt.getIconMaterial())
                .setName(MessageUtils.colorize(hunt.getDisplayName()))
                .setLore(language.messageList("Gui.HuntEditSummaryLore").stream()
                        .map(line -> line.replace(HUNT, hunt.getId())
                                .replace("%state%", hunt.getState().getLocalizedName(language))
                                .replace("%headCount%", String.valueOf(hunt.getHeadCount())))
                        .toList())
                .toItemStack()));

        menu.setItem(0, 11, new ItemGUI(new ItemBuilder(Material.NAME_TAG)
                .setName(language.message("Gui.HuntEditIdentity"))
                .setLore(language.messageList("Gui.HuntEditIdentityLore"))
                .toItemStack(), true)
                .addOnClickEvent(event -> withHunt(player, hunt.getId(), current -> openIdentity(player, current))));

        menu.setItem(0, 13, new ItemGUI(new ItemBuilder(Material.REPEATER)
                .setName(language.message("Gui.HuntEditBehaviors"))
                .setLore(language.messageList("Gui.HuntEditBehaviorsLore"))
                .toItemStack(), true)
                .addOnClickEvent(event -> registry.getGuiService().getHuntBehaviorsGui().open(player, hunt.getId())));

        menu.setItem(0, 15, new ItemGUI(new ItemBuilder(hunt.getRequirements().isEmpty() ? Material.BOOK : Material.WRITTEN_BOOK)
                .setName(language.message("Gui.HuntEditRequirements"))
                .setLore(language.messageList("Gui.HuntEditRequirementsLore").stream()
                        .map(line -> line.replace("%count%", String.valueOf(hunt.getRequirements().size())))
                        .toList())
                .toItemStack(), true)
                .addOnClickEvent(event -> withHunt(player, hunt.getId(), current -> registry.getGuiService().getRequirementsGui()
                        .open(player, current.getRequirements(),
                                set -> applyRequirements(player, current.getId(), set),
                                p -> open(p, current.getId())))));

        int[] slots = {19, 21, 23, 25};
        var pages = HuntSettingsPage.values();
        for (int i = 0; i < pages.length; i++) {
            var page = pages[i];
            menu.setItem(0, slots[i], new ItemGUI(new ItemBuilder(page.icon())
                    .setName(language.message(page.nameKey()))
                    .setLore(language.messageList(page.loreKey()))
                    .hideDetails()
                    .toItemStack(), true)
                    .addOnClickEvent(event -> {
                        var settings = registry.getGuiService().getHuntSettingsMenu();
                        settings.open(player, settings.forHunt(hunt.getId()), page);
                    }));
        }

        menu.setPaginationButtonBuilder((type, inventory) -> {
            if (type != HBPaginationButtonType.CLOSE_BUTTON) {
                return null;
            }
            return new ItemGUI(registry.getConfigService().guiCloseIcon()
                    .setName(language.message("Gui.Close"))
                    .setLore(language.messageList("Gui.CloseLore"))
                    .toItemStack())
                    .addOnClickEvent(event -> event.getWhoClicked().closeInventory());
        });

        player.openInventory(menu.getInventory());
    }

    private void openIdentity(Player player, HBHunt hunt) {
        var identity = new HuntIdentityGui.Identity(hunt.getDisplayName(), hunt.getIcon(), hunt.getPriority(), hunt.getState());
        registry.getGuiService().getHuntIdentityGui().open(player, identity,
                edited -> {
                    var updated = applyIdentity(player, hunt.getId(), edited);
                    if (updated != null) {
                        openIdentity(player, updated);
                    }
                },
                p -> open(p, hunt.getId()));
    }

    HBHunt applyIdentity(Player player, String huntId, HuntIdentityGui.Identity identity) {
        var hunt = registry.getHuntService().getHuntById(huntId);
        if (hunt == null) {
            refuseGone(registry, player, huntId);
            return null;
        }

        boolean renamed = !hunt.getDisplayName().equals(identity.displayName());
        hunt.setDisplayName(identity.displayName());
        hunt.setIcon(identity.icon());
        hunt.setPriority(identity.priority());
        registry.getHuntConfigService().saveHunt(hunt);

        try {
            if (renamed) {
                registry.getStorageService().updateHuntNameInDb(huntId, identity.displayName());
            }
            if (identity.state() != hunt.getState()) {
                registry.getHuntService().switchState(hunt, identity.state());
            }
            registry.getStorageService().incrementHuntVersion();
        } catch (InternalException e) {
            player.sendMessage(registry.getLanguageService().message("Messages.StorageError"));
        }
        return hunt;
    }

    void applyRequirements(Player player, String huntId, RequirementSet requirements) {
        var hunt = registry.getHuntService().getHuntById(huntId);
        if (hunt == null) {
            refuseGone(registry, player, huntId);
            return;
        }

        hunt.setRequirements(requirements);
        registry.getHuntConfigService().saveHunt(hunt);
        registry.getStorageService().incrementHuntVersion();

        var reason = registry.getAreaEnforcementService().sanitizeArea(hunt);
        if (reason != null) {
            player.sendMessage(registry.getLanguageService().message("Messages.HuntEditAreaDisabled")
                    .replace(HUNT, huntId)
                    .replace("%reason%", reason));
        }
        if (hunt.getBehaviors().stream().anyMatch(b -> b instanceof SpawnBehavior spawn
                && spawn.placement() == SpawnBehavior.Placement.AREA)) {
            registry.getSpawnService().reconfigure(hunt);
        }

        player.sendMessage(registry.getLanguageService().message("Messages.HuntEditSaved")
                .replace(HUNT, huntId)
                .replace(DISPLAY_NAME, hunt.getDisplayName()));
        open(player, huntId);
    }

    private void withHunt(Player player, String huntId, java.util.function.Consumer<HBHunt> action) {
        var hunt = registry.getHuntService().getHuntById(huntId);
        if (hunt == null) {
            refuseGone(registry, player, huntId);
            return;
        }
        action.accept(hunt);
    }

    static void refuseGone(ServiceRegistry registry, Player player, String huntId) {
        player.closeInventory();
        player.sendMessage(registry.getLanguageService().message("Messages.HuntEditGone").replace(HUNT, huntId));
    }
}
