package fr.aerwyn81.headblocks.services.gui.types.settings;

import fr.aerwyn81.headblocks.ServiceRegistry;
import fr.aerwyn81.headblocks.data.TieredReward;
import fr.aerwyn81.headblocks.utils.bukkit.ItemBuilder;
import fr.aerwyn81.headblocks.utils.gui.HBMenu;
import fr.aerwyn81.headblocks.utils.gui.ItemGUI;
import fr.aerwyn81.headblocks.utils.gui.pagination.HBPaginationButtonType;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;
import java.util.stream.IntStream;

public class TieredRewardsGui {
    private static final String LEVEL = "%level%";
    private static final String VALUE = "%value%";
    private static final int MAX_TIERS = 27;

    private record Session(List<TieredReward> tiers, Consumer<List<TieredReward>> onChange, Consumer<Player> onBack) {
    }

    private record TierField<T>(String key, Material icon, SettingEditor<T> editor,
                                java.util.function.Function<TieredReward, T> read,
                                java.util.function.BiFunction<TieredReward, T, TieredReward> write) {
    }

    private static final List<TierField<?>> FIELDS = List.of(
            new TierField<>("messages", Material.PAPER, SettingEditors.lines(), TieredReward::messages,
                    (tier, value) -> new TieredReward(tier.level(), value, tier.commands(), tier.broadcastMessages(), tier.slotsRequired(), tier.isRandom())),
            new TierField<>("commands", Material.COMMAND_BLOCK, SettingEditors.lines(), TieredReward::commands,
                    (tier, value) -> new TieredReward(tier.level(), tier.messages(), value, tier.broadcastMessages(), tier.slotsRequired(), tier.isRandom())),
            new TierField<>("broadcast", Material.BELL, SettingEditors.lines(), TieredReward::broadcastMessages,
                    (tier, value) -> new TieredReward(tier.level(), tier.messages(), tier.commands(), value, tier.slotsRequired(), tier.isRandom())),
            new TierField<>("slotsRequired", Material.CHEST, SettingEditors.integer(1, 9, -1, 36), TieredReward::slotsRequired,
                    (tier, value) -> new TieredReward(tier.level(), tier.messages(), tier.commands(), tier.broadcastMessages(), value, tier.isRandom())),
            new TierField<>("random", Material.COMPARATOR, SettingEditors.toggle(), TieredReward::isRandom,
                    (tier, value) -> new TieredReward(tier.level(), tier.messages(), tier.commands(), tier.broadcastMessages(), tier.slotsRequired(), value)));

    private final ServiceRegistry registry;
    private final ConcurrentHashMap<UUID, Session> sessions = new ConcurrentHashMap<>();

    public TieredRewardsGui(ServiceRegistry registry) {
        this.registry = registry;
    }

    public void open(Player player, List<TieredReward> tiers, Consumer<List<TieredReward>> onChange, Consumer<Player> onBack) {
        begin(player, tiers, onChange, onBack);
        openList(player);
    }

    void begin(Player player, List<TieredReward> tiers, Consumer<List<TieredReward>> onChange, Consumer<Player> onBack) {
        List<TieredReward> source = tiers != null ? tiers : List.of();
        var copy = new ArrayList<>(source);
        copy.sort(Comparator.comparingInt(TieredReward::level));
        sessions.put(player.getUniqueId(), new Session(copy, onChange, onBack));
    }

    public void clearState(UUID playerUuid) {
        sessions.remove(playerUuid);
    }

    private void openList(Player player) {
        var session = sessions.get(player.getUniqueId());
        if (session == null) {
            return;
        }
        var language = registry.getLanguageService();

        var menu = new HBMenu(registry.getPluginProvider().getJavaPlugin(), registry.getGuiService(),
                language.message("Gui.TieredRewardsTitle"), false, 5);
        IntStream.range(0, 45).forEach(index -> menu.setItem(0, index,
                new ItemGUI(new ItemBuilder(Material.GRAY_STAINED_GLASS_PANE).setName("§7").toItemStack())));

        var tiers = session.tiers();
        for (int i = 0; i < tiers.size() && i < MAX_TIERS; i++) {
            var tier = tiers.get(i);
            menu.setItem(0, i, new ItemGUI(new ItemBuilder(Material.EXPERIENCE_BOTTLE)
                    .setName(language.message("Gui.TieredRewardsLevel").replace(LEVEL, String.valueOf(tier.level())))
                    .setLore(language.messageList("Gui.TieredRewardsLevelLore").stream()
                            .map(line -> line.replace("%messages%", String.valueOf(tier.messages().size()))
                                    .replace("%commands%", String.valueOf(tier.commands().size())))
                            .toList())
                    .toItemStack(), true)
                    .addOnClickEvent(event -> {
                        if (event.getClick() == ClickType.SHIFT_RIGHT) {
                            update(player, list -> {
                                list.removeIf(existing -> existing.level() == tier.level());
                                return list;
                            });
                            openList(player);
                        } else {
                            openTier(player, tier.level());
                        }
                    }));
        }

        if (tiers.size() < MAX_TIERS) {
            menu.setItem(0, 40, new ItemGUI(new ItemBuilder(Material.LIME_DYE)
                    .setName(language.message("Gui.TieredRewardsAdd"))
                    .setLore(language.messageList("Gui.TieredRewardsAddLore"))
                    .toItemStack(), true)
                    .addOnClickEvent(event -> promptLevel(player)));
        }

        menu.setPaginationButtonBuilder((type, inventory) -> {
            if (type != HBPaginationButtonType.CLOSE_BUTTON) {
                return null;
            }
            return backButton(event -> {
                var done = sessions.remove(player.getUniqueId());
                if (done != null) {
                    done.onBack().accept(player);
                }
            });
        });

        player.openInventory(menu.getInventory());
    }

    private void promptLevel(Player player) {
        var language = registry.getLanguageService();
        registry.getChatPromptService().prompt(player, language.message("Gui.TieredRewardsLevelPrompt"),
                input -> {
                    var level = addTier(player, input);
                    if (level == null) {
                        player.sendMessage(language.message("Gui.SettingInvalid").replace(VALUE, input));
                        openList(player);
                        return;
                    }
                    openTier(player, level);
                },
                this::openList);
    }

    Integer addTier(Player player, String input) {
        var session = sessions.get(player.getUniqueId());
        int level;
        try {
            level = Integer.parseInt(input.trim());
        } catch (NumberFormatException e) {
            return null;
        }
        if (session == null || level <= 0 || session.tiers().stream().anyMatch(tier -> tier.level() == level)) {
            return null;
        }
        update(player, list -> {
            list.add(new TieredReward(level, List.of(), List.of(), List.of(), -1, false));
            list.sort(Comparator.comparingInt(TieredReward::level));
            return list;
        });
        return level;
    }

    List<TieredReward> tiersOf(Player player) {
        var session = sessions.get(player.getUniqueId());
        return session == null ? null : session.tiers();
    }

    private void openTier(Player player, int level) {
        var tier = tier(player, level);
        if (tier == null) {
            openList(player);
            return;
        }
        var language = registry.getLanguageService();

        var menu = new HBMenu(registry.getPluginProvider().getJavaPlugin(), registry.getGuiService(),
                language.message("Gui.TieredRewardsLevel").replace(LEVEL, String.valueOf(level)), false, 3);
        IntStream.range(0, 27).forEach(index -> menu.setItem(0, index,
                new ItemGUI(new ItemBuilder(Material.GRAY_STAINED_GLASS_PANE).setName("§7").toItemStack())));

        int[] slots = {10, 11, 12, 14, 16};
        for (int i = 0; i < FIELDS.size(); i++) {
            menu.setItem(0, slots[i], fieldItem(player, level, tier, FIELDS.get(i)));
        }

        menu.setPaginationButtonBuilder((type, inventory) -> type == HBPaginationButtonType.CLOSE_BUTTON
                ? backButton(event -> openList(player))
                : null);

        player.openInventory(menu.getInventory());
    }

    private <T> ItemGUI fieldItem(Player player, int level, TieredReward tier, TierField<T> field) {
        var language = registry.getLanguageService();
        T current = field.read().apply(tier);
        List<String> lore = new ArrayList<>(language.messageList("Gui.Tier." + field.key() + ".Lore"));
        lore.add("");
        lore.addAll(HuntSettingsMenu.valueLines(language, field.editor().display(current, language)));
        lore.add("");
        lore.addAll(field.editor().controls(language));

        return new ItemGUI(new ItemBuilder(field.icon())
                .setName(language.message("Gui.Tier." + field.key() + ".Name"))
                .setLore(lore)
                .hideDetails()
                .toItemStack(), true)
                .addOnClickEvent(event -> field.editor().onClick(new SettingClick<>(registry, player, null, true,
                        event.getClick(), current,
                        updated -> {
                            update(player, list -> {
                                list.replaceAll(existing -> existing.level() == level ? field.write().apply(existing, updated) : existing);
                                return list;
                            });
                            openTier(player, level);
                        },
                        updated -> {
                        },
                        () -> openTier(player, level),
                        language.messageList("Gui.SettingPlaceholders.Found"))));
    }

    private TieredReward tier(Player player, int level) {
        var session = sessions.get(player.getUniqueId());
        return session == null ? null : session.tiers().stream().filter(tier -> tier.level() == level).findFirst().orElse(null);
    }

    private void update(Player player, UnaryOperator<List<TieredReward>> change) {
        var session = sessions.get(player.getUniqueId());
        if (session != null) {
            change.apply(session.tiers());
            session.onChange().accept(new ArrayList<>(session.tiers()));
        }
    }

    private ItemGUI backButton(Consumer<org.bukkit.event.inventory.InventoryClickEvent> onClick) {
        var language = registry.getLanguageService();
        return new ItemGUI(registry.getConfigService().guiBackIcon()
                .setName(language.message("Gui.Back"))
                .setLore(language.messageList("Gui.BackLore"))
                .toItemStack())
                .addOnClickEvent(onClick);
    }
}
