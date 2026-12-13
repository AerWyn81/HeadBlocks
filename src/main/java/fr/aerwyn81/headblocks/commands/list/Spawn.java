package fr.aerwyn81.headblocks.commands.list;

import fr.aerwyn81.headblocks.ServiceRegistry;
import fr.aerwyn81.headblocks.commands.Cmd;
import fr.aerwyn81.headblocks.commands.HBAnnotations;
import fr.aerwyn81.headblocks.data.hunt.HBHunt;
import fr.aerwyn81.headblocks.data.hunt.behavior.Behavior;
import fr.aerwyn81.headblocks.data.hunt.behavior.SpawnBehavior;
import fr.aerwyn81.headblocks.data.hunt.behavior.spawn.SpawnDraft;
import fr.aerwyn81.headblocks.data.hunt.behavior.spawn.SpawnPoint;
import fr.aerwyn81.headblocks.services.SpawnPool;
import fr.aerwyn81.headblocks.services.SpawnService;
import fr.aerwyn81.headblocks.utils.bukkit.HeadUtils;
import fr.aerwyn81.headblocks.utils.bukkit.ParticlesUtils;
import fr.aerwyn81.headblocks.utils.scheduler.Task;
import net.md_5.bungee.api.chat.ClickEvent;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.Location;
import org.bukkit.block.BlockFace;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.IntStream;

@HBAnnotations(command = "spawn", permission = "headblocks.admin", args = {"hunt"})
public class Spawn implements Cmd {
    private static final String INDEX_PLACEHOLDER = "%index%";
    private static final String PLAYER_ONLY = "Messages.PlayerOnly";
    private static final String HEADS = "heads";
    private static final String REROLL = "reroll";
    private static final String CONFIG = "config";
    private static final String SPAWN_USAGE = "Messages.SpawnUsage";
    private static final String DISPLAY_NAME_PLACEHOLDER = "%displayName%";
    private static final String POINT = "point";
    private static final String COUNT_PLACEHOLDER = "%count%";
    private static final String CLEAR = "clear";
    private static final String HUNT_PLACEHOLDER = "%hunt%";
    private static final String CONFIRM = "--confirm";

    private static final int TARGET_DISTANCE = 10;
    private static final int SHOW_SECONDS = 15;

    private final ServiceRegistry registry;
    private final Map<UUID, PendingConfig> pendingConfigs = new ConcurrentHashMap<>();

    private record PendingConfig(String huntId, SpawnDraft draft) {
    }

    public Spawn(ServiceRegistry registry) {
        this.registry = registry;
    }

    @Override
    public void perform(CommandSender sender, String[] args) {
        if (args.length < 3) {
            sender.sendMessage(registry.getLanguageService().message(SPAWN_USAGE));
            return;
        }

        var hunt = registry.getHuntService().getHuntById(args[1].toLowerCase());
        if (hunt == null) {
            sender.sendMessage(registry.getLanguageService().message("Messages.HuntNotFound")
                    .replace(HUNT_PLACEHOLDER, args[1]));
            return;
        }

        var behavior = behaviorOf(hunt);
        if (behavior == null) {
            sender.sendMessage(registry.getLanguageService().message("Messages.SpawnWrongBehavior")
                    .replace(HUNT_PLACEHOLDER, hunt.getId())
                    .replace(DISPLAY_NAME_PLACEHOLDER, hunt.getDisplayName()));
            return;
        }

        switch (args[2].toLowerCase()) {
            case POINT -> {
                if (behavior.placement() == SpawnBehavior.Placement.POINTS) {
                    handlePoint(sender, hunt, behavior, args);
                } else {
                    sender.sendMessage(registry.getLanguageService().message("Messages.SpawnPointsOnly")
                            .replace(HUNT_PLACEHOLDER, hunt.getId())
                            .replace(DISPLAY_NAME_PLACEHOLDER, hunt.getDisplayName()));
                }
            }
            case CONFIG -> {
                if (args.length > 3 && args[3].equalsIgnoreCase(CONFIRM)) {
                    confirmConfig(sender, hunt);
                } else {
                    openConfig(sender, hunt, behavior);
                }
            }
            case "add" -> addHeads(sender, hunt, args);
            case HEADS -> listHeads(sender, hunt);
            case REROLL -> {
                boolean reset = args.length > 3 && args[3].equalsIgnoreCase("reset");
                registry.getSpawnService().reroll(hunt, reset);
                sender.sendMessage(registry.getLanguageService().message("Messages.SpawnRerolled")
                        .replace(HUNT_PLACEHOLDER, hunt.getId())
                        .replace(DISPLAY_NAME_PLACEHOLDER, hunt.getDisplayName()));
            }
            case CLEAR -> {
                registry.getSpawnService().clear(hunt);
                sender.sendMessage(registry.getLanguageService().message("Messages.SpawnCleared")
                        .replace(HUNT_PLACEHOLDER, hunt.getId())
                        .replace(DISPLAY_NAME_PLACEHOLDER, hunt.getDisplayName()));
            }
            default -> sender.sendMessage(registry.getLanguageService().message(SPAWN_USAGE));
        }
    }

    private void addHeads(CommandSender sender, HBHunt hunt, String[] args) {
        int count = 1;
        if (args.length > 3) {
            try {
                count = Math.max(1, Integer.parseInt(args[3]));
            } catch (NumberFormatException e) {
                sender.sendMessage(registry.getLanguageService().message(SPAWN_USAGE));
                return;
            }
        }

        int requested = count;
        if (SpawnPool.pooledOf(hunt) != null) {
            if (registry.getSpawnService().isPoolFilling(hunt)) {
                sender.sendMessage(registry.getLanguageService().message("Messages.SpawnPoolFilling"));
                return;
            }
            registry.getSpawnService().pool().add(hunt, count, placed -> sendHeadsAdded(sender, hunt, placed, requested));
            return;
        }

        sendHeadsAdded(sender, hunt, registry.getSpawnService().addHeads(hunt, count), requested);
    }

    private void sendHeadsAdded(CommandSender sender, HBHunt hunt, int spawned, int requested) {
        sender.sendMessage(registry.getLanguageService().message("Messages.SpawnHeadsAdded")
                .replace(COUNT_PLACEHOLDER, String.valueOf(spawned))
                .replace("%requested%", String.valueOf(requested))
                .replace(HUNT_PLACEHOLDER, hunt.getId())
                .replace(DISPLAY_NAME_PLACEHOLDER, hunt.getDisplayName()));
    }

    private void listHeads(CommandSender sender, HBHunt hunt) {
        var heads = registry.getSpawnService().getActiveHeads(hunt.getId());
        if (heads.isEmpty()) {
            sender.sendMessage(registry.getLanguageService().message("Messages.SpawnActiveEmpty")
                    .replace(HUNT_PLACEHOLDER, hunt.getId())
                    .replace(DISPLAY_NAME_PLACEHOLDER, hunt.getDisplayName()));
            return;
        }

        sender.sendMessage(registry.getLanguageService().message("Messages.SpawnActiveHeader")
                .replace(HUNT_PLACEHOLDER, hunt.getId())
                .replace(DISPLAY_NAME_PLACEHOLDER, hunt.getDisplayName())
                .replace(COUNT_PLACEHOLDER, String.valueOf(heads.size())));

        for (var head : heads) {
            var location = head.getLocation();
            var line = registry.getLanguageService().message("Messages.SpawnActiveLine")
                    .replace("%name%", head.getNameOrUuid())
                    .replace("%world%", location.getWorld() == null ? "?" : location.getWorld().getName())
                    .replace("%x%", String.valueOf(location.getBlockX()))
                    .replace("%y%", String.valueOf(location.getBlockY()))
                    .replace("%z%", String.valueOf(location.getBlockZ()));

            if (sender instanceof Player player && location.getWorld() != null) {
                var component = new TextComponent(line);
                component.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, SpawnService.teleportCommand(location)));
                player.spigot().sendMessage(component);
            } else {
                sender.sendMessage(line);
            }
        }
    }

    private void openConfig(CommandSender sender, HBHunt hunt, SpawnBehavior behavior) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(registry.getLanguageService().message(PLAYER_ONLY));
            return;
        }

        registry.getGuiService().getSpawnConfigGui().open(player, SpawnDraft.of(behavior),
                draft -> {
                    player.closeInventory();
                    applyConfig(player, hunt, draft);
                },
                Player::closeInventory);
    }

    void applyConfig(Player player, HBHunt hunt, SpawnDraft draft) {
        var current = behaviorOf(hunt);
        if (current == null) {
            return;
        }

        draft.points = new ArrayList<>(current.points());
        var updated = draft.build(registry);
        if (current.perPlayer() && !sameSettings(current, updated)) {
            pendingConfigs.put(player.getUniqueId(), new PendingConfig(hunt.getId(), draft));
            player.sendMessage(registry.getLanguageService().message("Messages.SpawnPoolReplaceConfirm")
                    .replace(HUNT_PLACEHOLDER, hunt.getId())
                    .replace(DISPLAY_NAME_PLACEHOLDER, hunt.getDisplayName()));
            return;
        }

        save(player, hunt, current, updated);
    }

    private void confirmConfig(CommandSender sender, HBHunt hunt) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(registry.getLanguageService().message(PLAYER_ONLY));
            return;
        }

        var pending = pendingConfigs.remove(player.getUniqueId());
        var current = behaviorOf(hunt);
        if (pending == null || !pending.huntId().equals(hunt.getId()) || current == null) {
            player.sendMessage(registry.getLanguageService().message("Messages.SpawnConfigNothingToConfirm")
                    .replace(HUNT_PLACEHOLDER, hunt.getId())
                    .replace(DISPLAY_NAME_PLACEHOLDER, hunt.getDisplayName()));
            return;
        }

        pending.draft().points = new ArrayList<>(current.points());
        save(player, hunt, current, pending.draft().build(registry));
    }

    private void save(Player player, HBHunt hunt, SpawnBehavior current, SpawnBehavior updated) {
        var behaviors = new ArrayList<Behavior>(hunt.getBehaviors());
        behaviors.replaceAll(behavior -> behavior == current ? updated : behavior);
        hunt.setBehaviors(behaviors);

        registry.getHuntConfigService().saveHunt(hunt);
        registry.getStorageService().incrementHuntVersion();
        registry.getAreaEnforcementService().sanitizeAreaHunts();

        boolean replacesPool = current.perPlayer() && updated.perPlayer() && !sameSettings(current, updated);
        if (current.perPlayer() && !updated.perPlayer()) {
            registry.getSpawnService().pool().clear(hunt);
        }
        if (replacesPool) {
            registry.getSpawnService().pool().reroll(hunt, placed -> {
            });
        } else {
            registry.getSpawnService().reconfigure(hunt);
        }

        player.sendMessage(registry.getLanguageService().message("Messages.SpawnConfigSaved")
                .replace(HUNT_PLACEHOLDER, hunt.getId())
                .replace(DISPLAY_NAME_PLACEHOLDER, hunt.getDisplayName()));
        if (replacesPool) {
            player.sendMessage(registry.getLanguageService().message("Messages.SpawnPoolReplaced")
                    .replace(HUNT_PLACEHOLDER, hunt.getId())
                    .replace(DISPLAY_NAME_PLACEHOLDER, hunt.getDisplayName()));
        }
        if (updated.placement() == SpawnBehavior.Placement.AREA && SpawnBehavior.areaOf(hunt) == null) {
            player.sendMessage(registry.getLanguageService().message("Messages.SpawnNeedsArea"));
        }
    }

    private void handlePoint(CommandSender sender, HBHunt hunt, SpawnBehavior behavior, String[] args) {
        var action = args.length > 3 ? args[3].toLowerCase() : "";
        switch (action) {
            case "add" -> addPoint(sender, hunt, behavior);
            case "remove" -> removePoint(sender, hunt, behavior, args);
            case "list" -> listPoints(sender, hunt, behavior);
            case "show" -> showPoints(sender, behavior);
            default -> sender.sendMessage(registry.getLanguageService().message(SPAWN_USAGE));
        }
    }

    private void addPoint(CommandSender sender, HBHunt hunt, SpawnBehavior behavior) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(registry.getLanguageService().message(PLAYER_ONLY));
            return;
        }

        var target = targetedSpot(player);
        if (target == null) {
            player.sendMessage(registry.getLanguageService().message("Messages.SpawnNoTarget"));
            return;
        }

        if (behavior.points().stream().anyMatch(point -> point.matches(target))) {
            player.sendMessage(registry.getLanguageService().message("Messages.SpawnPointExists"));
            return;
        }

        if (registry.getAreaEnforcementService().isLocationOutsideArea(hunt, target)) {
            player.sendMessage(registry.getLanguageService().message("Messages.AreaHeadOutside")
                    .replace(HUNT_PLACEHOLDER, hunt.getId())
                    .replace(DISPLAY_NAME_PLACEHOLDER, hunt.getDisplayName()));
            return;
        }

        var points = new ArrayList<>(behavior.points());
        points.add(SpawnPoint.of(target, HeadUtils.snapYaw(player.getLocation().getYaw() + 180f)));
        replace(hunt, behavior, points);

        player.sendMessage(registry.getLanguageService().message("Messages.SpawnPointAdded")
                .replace(INDEX_PLACEHOLDER, String.valueOf(points.size()))
                .replace(HUNT_PLACEHOLDER, hunt.getId())
                .replace(DISPLAY_NAME_PLACEHOLDER, hunt.getDisplayName()));
    }

    private void removePoint(CommandSender sender, HBHunt hunt, SpawnBehavior behavior, String[] args) {
        var points = new ArrayList<>(behavior.points());
        int index = -1;

        if (args.length > 4) {
            try {
                index = Integer.parseInt(args[4]) - 1;
            } catch (NumberFormatException ignored) {
            }
        } else if (sender instanceof Player player) {
            var target = targetedSpot(player);
            index = target == null ? -1 : IntStream.range(0, points.size())
                    .filter(i -> points.get(i).matches(target) || points.get(i).matches(target.clone().add(0, -1, 0)))
                    .findFirst().orElse(-1);
        }

        if (index < 0 || index >= points.size()) {
            sender.sendMessage(registry.getLanguageService().message("Messages.SpawnPointNotFound"));
            return;
        }

        points.remove(index);
        replace(hunt, behavior, points);

        sender.sendMessage(registry.getLanguageService().message("Messages.SpawnPointRemoved")
                .replace(INDEX_PLACEHOLDER, String.valueOf(index + 1))
                .replace(HUNT_PLACEHOLDER, hunt.getId())
                .replace(DISPLAY_NAME_PLACEHOLDER, hunt.getDisplayName()));
    }

    private void listPoints(CommandSender sender, HBHunt hunt, SpawnBehavior behavior) {
        sender.sendMessage(registry.getLanguageService().message("Messages.SpawnPointListHeader")
                .replace(HUNT_PLACEHOLDER, hunt.getId())
                .replace(DISPLAY_NAME_PLACEHOLDER, hunt.getDisplayName())
                .replace(COUNT_PLACEHOLDER, String.valueOf(behavior.points().size())));

        var points = behavior.points();
        for (int i = 0; i < points.size(); i++) {
            var point = points.get(i);
            sender.sendMessage(registry.getLanguageService().message("Messages.SpawnPointListLine")
                    .replace(INDEX_PLACEHOLDER, String.valueOf(i + 1))
                    .replace("%world%", point.world())
                    .replace("%x%", String.valueOf(point.x()))
                    .replace("%y%", String.valueOf(point.y()))
                    .replace("%z%", String.valueOf(point.z())));
        }
    }

    private void showPoints(CommandSender sender, SpawnBehavior behavior) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(registry.getLanguageService().message(PLAYER_ONLY));
            return;
        }

        var locations = behavior.points().stream().map(SpawnPoint::toLocation)
                .filter(location -> location != null && location.getWorld() == player.getWorld())
                .map(location -> location.clone().add(0.5, 0.5, 0.5))
                .toList();

        var particle = ParticlesUtils.resolve("HAPPY_VILLAGER");
        var runs = new AtomicInteger();
        var task = new AtomicReference<Task>();
        task.set(registry.getScheduler().runTaskTimer(player.getLocation(), () -> {
            if (!player.isOnline() || runs.incrementAndGet() > SHOW_SECONDS) {
                task.get().cancel();
                return;
            }
            locations.forEach(location -> ParticlesUtils.spawn(location, particle, 10, null, player));
        }, 1L, 20L));

        player.sendMessage(registry.getLanguageService().message("Messages.SpawnPointsShown")
                .replace(COUNT_PLACEHOLDER, String.valueOf(locations.size())));
    }

    private Location targetedSpot(Player player) {
        var block = player.getTargetBlockExact(TARGET_DISTANCE);
        if (block == null || block.isEmpty()) {
            return null;
        }

        return block.getRelative(BlockFace.UP).getLocation();
    }

    private void replace(HBHunt hunt, SpawnBehavior behavior, List<SpawnPoint> points) {
        var behaviors = new ArrayList<Behavior>(hunt.getBehaviors());
        behaviors.replaceAll(current -> current == behavior ? behavior.withPoints(points) : current);
        hunt.setBehaviors(behaviors);

        registry.getHuntConfigService().saveHunt(hunt);
        registry.getStorageService().incrementHuntVersion();
        registry.getAreaEnforcementService().sanitizeAreaHunts();
        registry.getSpawnService().refresh(hunt);
    }

    static boolean sameSettings(SpawnBehavior first, SpawnBehavior second) {
        var a = new YamlConfiguration();
        var b = new YamlConfiguration();
        first.saveTo(a.createSection("spawn"));
        second.saveTo(b.createSection("spawn"));
        return a.saveToString().equals(b.saveToString());
    }

    private static SpawnBehavior behaviorOf(HBHunt hunt) {
        for (Behavior behavior : hunt.getBehaviors()) {
            if (behavior instanceof SpawnBehavior spawn) {
                return spawn;
            }
        }
        return null;
    }

    private boolean isPointsHunt(String huntId) {
        var hunt = registry.getHuntService().getHuntById(huntId.toLowerCase());
        var behavior = hunt == null ? null : behaviorOf(hunt);
        return behavior != null && behavior.placement() == SpawnBehavior.Placement.POINTS;
    }

    @Override
    public ArrayList<String> tabComplete(CommandSender sender, String[] args) {
        List<String> options = switch (args.length) {
            case 2 -> registry.getHuntService().getAllHunts().stream()
                    .filter(hunt -> behaviorOf(hunt) != null)
                    .map(HBHunt::getId)
                    .toList();
            case 3 -> isPointsHunt(args[1])
                    ? List.of(POINT, CONFIG, "add", HEADS, REROLL, CLEAR)
                    : List.of(CONFIG, "add", HEADS, REROLL, CLEAR);
            case 4 -> switch (args[2].toLowerCase()) {
                case POINT -> List.of("add", "remove", "list", "show");
                case REROLL -> List.of("reset");
                case CONFIG -> List.of(CONFIRM);
                default -> List.of();
            };
            default -> List.of();
        };

        return new ArrayList<>(options.stream().filter(option -> option.startsWith(args[args.length - 1].toLowerCase())).toList());
    }
}
