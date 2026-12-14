package fr.aerwyn81.headblocks.services.gui.types;

import fr.aerwyn81.headblocks.ServiceRegistry;
import fr.aerwyn81.headblocks.data.hunt.HBHunt;
import fr.aerwyn81.headblocks.data.hunt.behavior.*;
import fr.aerwyn81.headblocks.data.hunt.behavior.spawn.SpawnDraft;
import fr.aerwyn81.headblocks.data.hunt.requirement.types.AreaRequirement;
import fr.aerwyn81.headblocks.services.SpawnConfigChange;
import fr.aerwyn81.headblocks.services.TimedRunManager;
import fr.aerwyn81.headblocks.utils.bukkit.ItemBuilder;
import fr.aerwyn81.headblocks.utils.gui.HBMenu;
import fr.aerwyn81.headblocks.utils.gui.ItemGUI;
import fr.aerwyn81.headblocks.utils.gui.pagination.HBPaginationButtonType;
import fr.aerwyn81.headblocks.utils.internal.InternalException;
import fr.aerwyn81.headblocks.utils.internal.LogUtil;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.*;
import java.util.stream.IntStream;

public class HuntBehaviorsGui {
    static final String ORDERED = "ordered";
    static final String SCHEDULED = "scheduled";
    static final String TIMED = "timed";
    private static final Set<String> HOLDS_PROGRESS = Set.of(ORDERED, TIMED, SpawnBehavior.ID);
    private static final Set<String> EXCLUSIVE = Set.of(ORDERED, SpawnBehavior.ID);
    private static final String HUNT = "%hunt%";
    private static final String DISPLAY_NAME = "%displayName%";
    private static final String BEHAVIOR = "%behavior%";

    private final ServiceRegistry registry;

    public HuntBehaviorsGui(ServiceRegistry registry) {
        this.registry = registry;
    }

    public void open(Player player, String huntId) {
        var hunt = registry.getHuntService().getHuntById(huntId);
        if (hunt == null) {
            HuntEditGui.refuseGone(registry, player, huntId);
            return;
        }
        var language = registry.getLanguageService();

        var menu = new HBMenu(registry.getPluginProvider().getJavaPlugin(), registry.getGuiService(),
                language.message("Gui.HuntBehaviorsTitle"), false, 3);
        IntStream.range(0, 27).forEach(index -> menu.setItem(0, index,
                new ItemGUI(new ItemBuilder(Material.GRAY_STAINED_GLASS_PANE).setName("§7").toItemStack())));

        menu.setItem(0, 10, behaviorItem(player, hunt, ORDERED, "Gui.BehaviorOrderedName", "Gui.BehaviorOrderedLore"));
        menu.setItem(0, 12, behaviorItem(player, hunt, SCHEDULED, "Gui.BehaviorScheduledName", "Gui.BehaviorScheduledLore"));
        menu.setItem(0, 14, behaviorItem(player, hunt, TIMED, "Gui.BehaviorTimedName", "Gui.BehaviorTimedLore"));
        menu.setItem(0, 16, behaviorItem(player, hunt, SpawnBehavior.ID, "Gui.BehaviorSpawnName", "Gui.BehaviorSpawnLore"));

        menu.setPaginationButtonBuilder((type, inventory) -> {
            if (type != HBPaginationButtonType.CLOSE_BUTTON) {
                return null;
            }
            return new ItemGUI(registry.getConfigService().guiBackIcon()
                    .setName(language.message("Gui.Back"))
                    .setLore(language.messageList("Gui.BackLore"))
                    .toItemStack())
                    .addOnClickEvent(event -> registry.getGuiService().getHuntEditGui().open(player, huntId));
        });

        player.openInventory(menu.getInventory());
    }

    private ItemGUI behaviorItem(Player player, HBHunt hunt, String id, String nameKey, String loreKey) {
        var language = registry.getLanguageService();
        boolean selected = behaviorOf(hunt, id).isPresent();

        List<String> lore = new ArrayList<>(language.messageList(loreKey));
        lore.add("");
        lore.add(language.message(selected ? "Gui.BehaviorEnabled" : "Gui.BehaviorDisabled"));
        lore.addAll(language.messageList(selected ? "Gui.HuntBehaviorsSelectedActions" : "Gui.HuntBehaviorsAddAction"));

        return new ItemGUI(new ItemBuilder(selected ? Material.LIME_DYE : Material.GRAY_DYE)
                .setName(language.message(nameKey))
                .setLore(lore)
                .toItemStack(), true)
                .addOnClickEvent(event -> {
                    if (!selected) {
                        add(player, hunt.getId(), id);
                    } else if (event.isShiftClick() && event.isRightClick()) {
                        askRemove(player, hunt.getId(), id, language.message(nameKey));
                    } else {
                        configure(player, hunt.getId(), id);
                    }
                });
    }

    void add(Player player, String huntId, String id) {
        var hunt = registry.getHuntService().getHuntById(huntId);
        if (hunt == null) {
            HuntEditGui.refuseGone(registry, player, huntId);
            return;
        }

        if (EXCLUSIVE.contains(id) && hunt.getBehaviors().stream().anyMatch(b -> EXCLUSIVE.contains(b.getId()))) {
            player.sendMessage(registry.getLanguageService().message("Gui.HuntBehaviorsExclusive"));
            open(player, huntId);
            return;
        }

        if (SpawnBehavior.ID.equals(id) && hunt.getHeadCount() > 0) {
            player.sendMessage(registry.getLanguageService().message("Gui.HuntBehaviorsSpawnNeedsNoHeads")
                    .replace("%headCount%", String.valueOf(hunt.getHeadCount())));
            open(player, huntId);
            return;
        }

        switch (id) {
            case ORDERED -> {
                var updated = put(player, huntId, new OrderedBehavior(registry), false);
                if (updated != null) {
                    player.sendMessage(registry.getLanguageService().message("Gui.HuntBehaviorsOrderHint"));
                    openOrder(player, updated);
                }
            }
            case SCHEDULED -> editSchedule(player, huntId, null);
            case TIMED -> editTimed(player, huntId, null);
            default -> editSpawn(player, huntId, new SpawnDraft());
        }
    }

    private void configure(Player player, String huntId, String id) {
        var hunt = registry.getHuntService().getHuntById(huntId);
        if (hunt == null) {
            HuntEditGui.refuseGone(registry, player, huntId);
            return;
        }

        var current = behaviorOf(hunt, id).orElse(null);
        if (current instanceof ScheduledBehavior scheduled) {
            editSchedule(player, huntId, scheduled);
        } else if (current instanceof TimedBehavior timed) {
            editTimed(player, huntId, timed);
        } else if (current instanceof SpawnBehavior spawn) {
            editSpawn(player, huntId, SpawnDraft.of(spawn));
        } else {
            openOrder(player, hunt);
        }
    }

    private void editSchedule(Player player, String huntId, ScheduledBehavior current) {
        var scheduledGui = registry.getGuiService().getScheduledConfigManager();
        scheduledGui.clearState(player.getUniqueId());
        if (current != null) {
            scheduledGui.prefill(player.getUniqueId(), current.getScheduleMode());
        }
        scheduledGui.open(player, mode -> put(player, huntId, new ScheduledBehavior(registry, mode)),
                p -> open(p, huntId));
    }

    private void editTimed(Player player, String huntId, TimedBehavior current) {
        var timedGui = registry.getGuiService().getTimedConfigManager();
        timedGui.clearState(player.getUniqueId());
        if (current != null) {
            timedGui.prefill(player.getUniqueId(), new TimedConfigGui.TimedDraft(current.startPlateLocation(),
                    current.repeatable(), current.limitSeconds(), current.resetOnExpire()));
        }
        timedGui.open(player, draft -> {
            if (current != null && !sameBlock(current.startPlateLocation(), draft.plate())) {
                removePlate(current.startPlateLocation());
            }
            put(player, huntId, new TimedBehavior(registry, draft.plate(), draft.repeatable(), draft.limitSeconds(),
                    draft.resetOnExpire()));
        }, p -> open(p, huntId));
    }

    private void editSpawn(Player player, String huntId, SpawnDraft prefill) {
        registry.getGuiService().getSpawnConfigGui().open(player, prefill, draft -> {
            var hunt = registry.getHuntService().getHuntById(huntId);
            if (hunt == null) {
                HuntEditGui.refuseGone(registry, player, huntId);
                return;
            }
            if (draft.placement == SpawnBehavior.Placement.AREA && !hasArea(hunt)) {
                player.sendMessage(registry.getLanguageService().message("Messages.SpawnNeedsArea"));
                open(player, huntId);
                return;
            }

            var current = behaviorOf(hunt, SpawnBehavior.ID).map(SpawnBehavior.class::cast).orElse(null);
            if (current == null) {
                var added = put(player, huntId, draft.build(registry));
                if (added != null) {
                    registry.getSpawnService().refresh(added);
                    registry.getVisibilityService().refreshHiding();
                    pointsHint(player, huntId, draft);
                }
                return;
            }

            draft.points = new ArrayList<>(current.points());
            var updated = draft.build(registry);
            if (!SpawnConfigChange.redrawsPool(current, updated)) {
                replaceSpawn(player, hunt, current, updated, draft);
                return;
            }
            var language = registry.getLanguageService();
            registry.getGuiService().getConfirmGui().open(player,
                    language.message("Gui.HuntBehaviorsRedrawQuestion"),
                    language.messageList("Gui.HuntBehaviorsRedrawLore"),
                    p -> replaceSpawn(p, hunt, current, updated, draft),
                    p -> open(p, huntId));
        }, p -> open(p, huntId));
    }

    private void replaceSpawn(Player player, HBHunt hunt, SpawnBehavior current, SpawnBehavior updated, SpawnDraft draft) {
        if (registry.getHuntService().getHuntById(hunt.getId()) != hunt) {
            HuntEditGui.refuseGone(registry, player, hunt.getId());
            return;
        }
        SpawnConfigChange.apply(registry, hunt, current, updated);
        registry.getVisibilityService().refreshHiding();
        player.sendMessage(registry.getLanguageService().message("Messages.HuntEditSaved")
                .replace(HUNT, hunt.getId())
                .replace(DISPLAY_NAME, hunt.getDisplayName()));
        pointsHint(player, hunt.getId(), draft);
        open(player, hunt.getId());
    }

    private void pointsHint(Player player, String huntId, SpawnDraft draft) {
        if (draft.placement == SpawnBehavior.Placement.POINTS) {
            player.sendMessage(registry.getLanguageService().message("Messages.HuntSpawnPointsHint")
                    .replace(HUNT, huntId));
        }
    }

    private void askRemove(Player player, String huntId, String id, String behaviorName) {
        if (!HOLDS_PROGRESS.contains(id)) {
            remove(player, huntId, id);
            return;
        }

        var language = registry.getLanguageService();
        registry.getGuiService().getConfirmGui().open(player,
                language.message("Gui.HuntBehaviorsRemoveQuestion").replace(BEHAVIOR, behaviorName),
                language.messageList("Gui.HuntBehaviorsRemoveLore." + id),
                p -> remove(p, huntId, id),
                p -> open(p, huntId));
    }

    void remove(Player player, String huntId, String id) {
        var hunt = registry.getHuntService().getHuntById(huntId);
        if (hunt == null) {
            HuntEditGui.refuseGone(registry, player, huntId);
            return;
        }

        var removed = behaviorOf(hunt, id).orElse(null);
        if (removed == null) {
            open(player, huntId);
            return;
        }

        if (removed instanceof TimedBehavior timed) {
            TimedRunManager.leaveAllForHunt(huntId);
            removePlate(timed.startPlateLocation());
        }
        if (removed instanceof SpawnBehavior spawn) {
            if (spawn.perPlayer()) {
                registry.getSpawnService().pool().clear(hunt);
            }
            registry.getSpawnService().deleteHunt(huntId);
        }

        var behaviors = new ArrayList<>(hunt.getBehaviors());
        behaviors.remove(removed);
        save(hunt, behaviors);
        if (removed instanceof SpawnBehavior) {
            registry.getVisibilityService().refreshHiding();
        }

        if (HOLDS_PROGRESS.contains(id)) {
            resetProgress(hunt);
        }

        player.sendMessage(registry.getLanguageService().message(HOLDS_PROGRESS.contains(id)
                        ? "Messages.HuntBehaviorRemoved" : "Messages.HuntEditSaved")
                .replace(HUNT, huntId)
                .replace(DISPLAY_NAME, hunt.getDisplayName()));
        open(player, huntId);
    }

    private void openOrder(Player player, HBHunt hunt) {
        registry.getGuiService().getOrderManager().openOrderGuiForHunt(player, hunt, p -> open(p, hunt.getId()));
    }

    HBHunt put(Player player, String huntId, Behavior behavior) {
        return put(player, huntId, behavior, true);
    }

    private HBHunt put(Player player, String huntId, Behavior behavior, boolean reopen) {
        var hunt = registry.getHuntService().getHuntById(huntId);
        if (hunt == null) {
            HuntEditGui.refuseGone(registry, player, huntId);
            return null;
        }

        var behaviors = new ArrayList<>(hunt.getBehaviors());
        behaviors.removeIf(existing -> existing.getId().equals(behavior.getId()));
        behaviors.add(behavior);
        save(hunt, behaviors);

        player.sendMessage(registry.getLanguageService().message("Messages.HuntEditSaved")
                .replace(HUNT, huntId)
                .replace(DISPLAY_NAME, hunt.getDisplayName()));
        if (reopen) {
            open(player, huntId);
        }
        return hunt;
    }

    private void save(HBHunt hunt, List<Behavior> behaviors) {
        hunt.setBehaviors(behaviors);
        registry.getHuntConfigService().saveHunt(hunt);
        registry.getStorageService().incrementHuntVersion();
    }

    private void resetProgress(HBHunt hunt) {
        var online = Bukkit.getOnlinePlayers().stream().map(Player::getUniqueId).toList();
        registry.getScheduler().runTaskAsync(() -> {
            try {
                registry.getStorageService().deletePlayerProgressForHunt(hunt.getId());
                online.forEach(registry.getStorageService()::invalidateCachePlayer);
            } catch (InternalException e) {
                LogUtil.error("Cannot reset the progress of hunt {0}: {1}", hunt.getId(), e.getMessage());
                return;
            }
            for (UUID uuid : online) {
                var player = Bukkit.getPlayer(uuid);
                if (player != null) {
                    registry.getScheduler().runNow(player, () -> registry.getVisibilityService().onHuntReset(player, hunt));
                }
            }
        });
    }

    private static Optional<Behavior> behaviorOf(HBHunt hunt, String id) {
        return hunt.getBehaviors().stream().filter(behavior -> behavior.getId().equals(id)).findFirst();
    }

    private static boolean hasArea(HBHunt hunt) {
        return hunt.getRequirements() != null && hunt.getRequirements().findOrNull(AreaRequirement.class) != null;
    }

    private static boolean sameBlock(Location a, Location b) {
        return a != null && b != null && a.getWorld() == b.getWorld()
                && a.getBlockX() == b.getBlockX() && a.getBlockY() == b.getBlockY() && a.getBlockZ() == b.getBlockZ();
    }

    private static void removePlate(Location plate) {
        if (plate != null && plate.getWorld() != null && plate.getBlock().getType().name().endsWith("PRESSURE_PLATE")) {
            plate.getBlock().setType(Material.AIR);
        }
    }
}
