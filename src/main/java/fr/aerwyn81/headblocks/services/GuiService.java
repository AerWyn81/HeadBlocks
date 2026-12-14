package fr.aerwyn81.headblocks.services;

import fr.aerwyn81.headblocks.ServiceRegistry;
import fr.aerwyn81.headblocks.data.hunt.HBHunt;
import fr.aerwyn81.headblocks.platform.Platform;
import fr.aerwyn81.headblocks.services.gui.GuiBase;
import fr.aerwyn81.headblocks.services.gui.types.*;
import fr.aerwyn81.headblocks.services.gui.types.requirement.RequirementsGui;
import fr.aerwyn81.headblocks.services.gui.types.settings.HuntSettingsMenu;
import fr.aerwyn81.headblocks.services.gui.types.settings.TieredRewardsGui;
import fr.aerwyn81.headblocks.utils.bukkit.ItemBuilder;
import fr.aerwyn81.headblocks.utils.bukkit.PluginProvider;
import fr.aerwyn81.headblocks.utils.gui.HBMenu;
import fr.aerwyn81.headblocks.utils.gui.ItemGUI;
import fr.aerwyn81.headblocks.utils.gui.pagination.HBPaginationButtonType;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.function.BiConsumer;
import java.util.stream.IntStream;

public class GuiService {
    private final ConfigService configService;
    private final LanguageService languageService;
    private final HuntService huntService;
    private final HeadService headService;
    private final PluginProvider pluginProvider;
    private final Platform platform;

    private final RewardsGui rewardsManager;
    private final OrderGui orderManager;
    private final HintGui hintManager;
    private final BehaviorSelectionGui behaviorSelectionManager;
    private final PresetsGui presetsGui;
    private final HuntEditGui huntEditGui;
    private final HuntIdentityGui huntIdentityGui;
    private final HuntBehaviorsGui huntBehaviorsGui;
    private final ConfirmGui confirmGui;
    private final HuntSettingsMenu huntSettingsMenu;
    private final TieredRewardsGui tieredRewardsGui;
    private final TimedConfigGui timedConfigManager;
    private final ScheduledConfigGui scheduledConfigManager;
    private final RequirementsGui requirementsGui;
    private final CatalogGui catalogGui;
    private final SpawnConfigGui spawnConfigGui;

    // --- Constructor ---

    public GuiService(ConfigService configService, LanguageService languageService,
                      HuntService huntService, HeadService headService, PluginProvider pluginProvider,
                      ServiceRegistry registry) {
        this.configService = configService;
        this.languageService = languageService;
        this.huntService = huntService;
        this.headService = headService;
        this.pluginProvider = pluginProvider;
        this.platform = registry.getPlatform();

        this.rewardsManager = new RewardsGui(registry);
        this.orderManager = new OrderGui(registry);
        this.hintManager = new HintGui(registry);
        this.behaviorSelectionManager = new BehaviorSelectionGui(registry);
        this.timedConfigManager = new TimedConfigGui(registry);
        this.scheduledConfigManager = new ScheduledConfigGui(registry);
        this.requirementsGui = new RequirementsGui(registry);
        this.catalogGui = new CatalogGui(registry);
        this.spawnConfigGui = new SpawnConfigGui(registry);
        this.presetsGui = new PresetsGui(registry);
        this.huntEditGui = new HuntEditGui(registry);
        this.huntIdentityGui = new HuntIdentityGui(registry);
        this.huntBehaviorsGui = new HuntBehaviorsGui(registry);
        this.confirmGui = new ConfirmGui(registry);
        this.huntSettingsMenu = new HuntSettingsMenu(registry);
        this.tieredRewardsGui = new TieredRewardsGui(registry);
    }

    public PresetsGui getPresetsGui() {
        return presetsGui;
    }

    public HuntEditGui getHuntEditGui() {
        return huntEditGui;
    }

    public HuntIdentityGui getHuntIdentityGui() {
        return huntIdentityGui;
    }

    public HuntBehaviorsGui getHuntBehaviorsGui() {
        return huntBehaviorsGui;
    }

    public ConfirmGui getConfirmGui() {
        return confirmGui;
    }

    public HuntSettingsMenu getHuntSettingsMenu() {
        return huntSettingsMenu;
    }

    public TieredRewardsGui getTieredRewardsGui() {
        return tieredRewardsGui;
    }

    // --- Instance methods ---

    public void clearCache() {
        GuiBase.clearSharedCache();

        rewardsManager.clearCache();
        hintManager.clearCache();
    }

    public RewardsGui getRewardsManager() {
        return rewardsManager;
    }

    public OrderGui getOrderManager() {
        return orderManager;
    }

    public HintGui getHintManager() {
        return hintManager;
    }

    public BehaviorSelectionGui getBehaviorSelectionManager() {
        return behaviorSelectionManager;
    }

    public TimedConfigGui getTimedConfigManager() {
        return timedConfigManager;
    }

    public ScheduledConfigGui getScheduledConfigManager() {
        return scheduledConfigManager;
    }

    public RequirementsGui getRequirementsGui() {
        return requirementsGui;
    }

    public CatalogGui getCatalogGui() {
        return catalogGui;
    }

    public SpawnConfigGui getSpawnConfigGui() {
        return spawnConfigGui;
    }

    public Platform getPlatform() {
        return platform;
    }

    public void openHuntSelectionOrDirect(Player player, BiConsumer<Player, HBHunt> callback) {
        var hunts = huntService.getAllHunts();

        if (!huntService.isMultiHunt()) {
            callback.accept(player, hunts.iterator().next());
            return;
        }

        var huntSelectionMenu = new HBMenu(pluginProvider.getJavaPlugin(), this,
                languageService.message("Gui.TitleHuntSelection"), true, 5);

        int index = 0;
        for (HBHunt hunt : hunts) {
            var headCount = headService.getHeadLocationsForHunt(hunt).size();

            var huntItemGui = new ItemGUI(new ItemBuilder(hunt.getIconMaterial())
                    .setName(languageService.message("Gui.HuntSelectionItemName")
                            .replace("%huntName%", hunt.getDisplayName()))
                    .setLore(languageService.messageList("Gui.HuntSelectionItemLore").stream().map(s -> s
                                    .replace("%huntName%", hunt.getDisplayName())
                                    .replace("%headCount%", String.valueOf(headCount))
                                    .replace("%state%", hunt.getState().getLocalizedName(languageService)))
                            .toList())
                    .toItemStack(), true)
                    .addOnClickEvent(event -> callback.accept((Player) event.getWhoClicked(), hunt));

            huntSelectionMenu.addItem(index, huntItemGui);
            index++;
        }

        player.openInventory(huntSelectionMenu.getInventory());
    }

    public void openOptionsGui(Player p) {
        var optionsMenu = new HBMenu(pluginProvider.getJavaPlugin(), this, languageService.message("Gui.TitleOptions"), false, 2);

        optionsMenu.setItem(0, 11, new ItemGUI(new ItemBuilder(Material.ENDER_EYE)
                .setName(languageService.message("Gui.HintName"))
                .setLore(languageService.messageList("Gui.HintLore"))
                .toItemStack(), true)
                .addOnClickEvent(event -> hintManager.openHintGui((Player) event.getWhoClicked())));

        optionsMenu.setItem(0, 13, new ItemGUI(new ItemBuilder(Material.CLOCK)
                .setName(languageService.message("Gui.OrderName"))
                .setLore(languageService.messageList("Gui.OrderLore"))
                .toItemStack(), true)
                .addOnClickEvent(event -> orderManager.openOrderGui((Player) event.getWhoClicked())));

        optionsMenu.setItem(0, 15, new ItemGUI(new ItemBuilder(Material.DIAMOND)
                .setName(languageService.message("Gui.RewardsName"))
                .setLore(languageService.messageList("Gui.RewardsLore"))
                .toItemStack(), true)
                .addOnClickEvent(event -> rewardsManager.openRewardsSelectionGui((Player) event.getWhoClicked(), null)));

        int[] borders = {0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 12, 14, 16, 17};
        IntStream.range(0, borders.length).map(i -> borders.length - i - 1).forEach(
                index -> optionsMenu.setItem(0, borders[index], new ItemGUI(configService.guiBorderIcon().setName("§7").toItemStack()))
        );

        p.openInventory(optionsMenu.getInventory());
    }

    public ItemGUI getDefaultPaginationButtonBuilder(HBPaginationButtonType type, HBMenu inventory) {
        switch (type) {
            case BACK_BUTTON:
                if (inventory.isNestedMenu()) {
                    return new ItemGUI(configService.guiBackIcon()
                            .setName(languageService.message("Gui.Back"))
                            .setLore(languageService.messageList("Gui.BackLore"))
                            .toItemStack()
                    ).addOnClickEvent(e -> openOptionsGui((Player) e.getWhoClicked()));
                } else {
                    return new ItemGUI(configService.guiBorderIcon().setName("§7").toItemStack());
                }
            case PREV_BUTTON:
                if (inventory.getCurrentPage() > 0) {
                    return new ItemGUI(configService.guiPreviousIcon()
                            .setName(languageService.message("Gui.Previous"))
                            .setLore(languageService.messageList("Gui.PreviousLore")
                                    .stream().map(s -> s.replace("%page%", String.valueOf(inventory.getCurrentPage()))).toList())
                            .toItemStack()
                    ).addOnClickEvent(event -> inventory.previousPage(event.getWhoClicked()));
                } else {
                    return new ItemGUI(configService.guiBorderIcon().setName("§7").toItemStack());
                }
            case NEXT_BUTTON:
                if (inventory.getCurrentPage() < inventory.getMaxPage() - 1) {
                    return new ItemGUI(configService.guiNextIcon()
                            .setName(languageService.message("Gui.Next"))
                            .setLore(languageService.messageList("Gui.NextLore")
                                    .stream().map(s -> s.replace("%page%", String.valueOf((inventory.getCurrentPage() + 2)))).toList())
                            .toItemStack()
                    ).addOnClickEvent(event -> inventory.nextPage(event.getWhoClicked()));
                } else {
                    return new ItemGUI(configService.guiBorderIcon().setName("§7").toItemStack());
                }
            case CLOSE_BUTTON:
                return new ItemGUI(configService.guiCloseIcon()
                        .setName(languageService.message("Gui.Close"))
                        .setLore(languageService.messageList("Gui.CloseLore"))
                        .toItemStack()
                ).addOnClickEvent(event -> event.getWhoClicked().closeInventory());
            default:
                return new ItemGUI(configService.guiBorderIcon().setName("§7").toItemStack());
        }
    }

}
