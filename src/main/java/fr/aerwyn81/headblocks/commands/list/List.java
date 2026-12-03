package fr.aerwyn81.headblocks.commands.list;

import fr.aerwyn81.headblocks.ServiceRegistry;
import fr.aerwyn81.headblocks.commands.Cmd;
import fr.aerwyn81.headblocks.commands.HBAnnotations;
import fr.aerwyn81.headblocks.data.HeadLocation;
import fr.aerwyn81.headblocks.data.hunt.HBHunt;
import fr.aerwyn81.headblocks.utils.bukkit.LocationUtils;
import fr.aerwyn81.headblocks.utils.chat.ChatPageUtils;
import fr.aerwyn81.headblocks.utils.message.MessageUtils;
import net.md_5.bungee.api.chat.ClickEvent;
import net.md_5.bungee.api.chat.HoverEvent;
import net.md_5.bungee.api.chat.TextComponent;
import net.md_5.bungee.api.chat.hover.content.Text;
import org.apache.commons.lang3.math.NumberUtils;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.stream.Collectors;

@HBAnnotations(command = "list", permission = "headblocks.admin", alias = "l")
public class List implements Cmd {
    private final ServiceRegistry registry;

    public List(ServiceRegistry registry) {
        this.registry = registry;
    }

    @Override
    public void perform(CommandSender sender, String[] args) {
        String huntFilter = null;
        if (args.length >= 2 && !NumberUtils.isDigits(args[1])) {
            huntFilter = args[1];
        }

        if (huntFilter != null && registry.getHuntService().getHuntById(huntFilter) == null) {
            sender.sendMessage(registry.getLanguageService().message("Messages.HuntNotFound")
                    .replace("%hunt%", huntFilter));
            return;
        }

        final String filter = huntFilter;
        ArrayList<HeadLocation> headLocations = listedHeads(filter);

        if (headLocations.isEmpty()) {
            sender.sendMessage(registry.getLanguageService().message("Messages.ListHeadEmpty"));
            return;
        }

        ChatPageUtils cpu = new ChatPageUtils(sender, registry.getLanguageService())
                .entriesCount(headLocations.size())
                .currentPage(args);

        String message = registry.getLanguageService().message("Chat.ListTitle")
                .replace("%headCount%", String.valueOf(headLocations.size()));
        if (sender instanceof Player) {
            TextComponent titleComponent = new TextComponent(message);
            cpu.addTitleLine(titleComponent);
        } else {
            sender.sendMessage(message);
        }

        boolean showHuntSeparator = registry.getHuntService().isMultiHunt() && filter == null;
        String lastHuntId = null;

        for (int i = cpu.getFirstPos(); i < cpu.getFirstPos() + cpu.getPageHeight() && i < cpu.getSize(); i++) {
            HeadLocation headLocation = headLocations.get(i);

            if (showHuntSeparator && !headLocation.getHuntId().equals(lastHuntId)) {
                lastHuntId = headLocation.getHuntId();
                addHuntSeparator(sender, cpu, lastHuntId);
            }

            addHeadLine(sender, cpu, headLocation);
        }

        cpu.addPageLine("list" + (filter != null ? " " + filter : ""));
        cpu.build();
    }

    private ArrayList<HeadLocation> listedHeads(String filter) {
        ArrayList<HeadLocation> headLocations = new ArrayList<>(registry.getHeadService().getHeadLocations());

        if (filter != null) {
            headLocations.removeIf(h -> !filter.equals(h.getHuntId()));
        }

        if (registry.getHuntService().isMultiHunt()) {
            headLocations.sort(Comparator.comparing(HeadLocation::getHuntId));
        }

        return headLocations;
    }

    private void addHuntSeparator(CommandSender sender, ChatPageUtils cpu, String huntId) {
        HBHunt hunt = registry.getHuntService().getHuntById(huntId);
        String huntName = hunt != null ? hunt.getDisplayName() : huntId;
        String separator = registry.getLanguageService().message("Chat.HuntSeparator")
                .replace("%hunt%", huntName);
        if (sender instanceof Player) {
            cpu.addLine(new TextComponent(separator));
        } else {
            sender.sendMessage(separator);
        }
    }

    private void addHeadLine(CommandSender sender, ChatPageUtils cpu, HeadLocation headLocation) {
        TextComponent msg = new TextComponent(MessageUtils.colorize((headLocation.isCharged() ? "&6" : "&7| &c&o") + headLocation.getNameOrUuid()));
        TextComponent space = new TextComponent(" ");

        if (headLocation.isCharged()) {
            if (sender instanceof Player) {
                addChargedHeadLine(cpu, headLocation, msg, space);
            } else {
                sender.sendMessage(MessageUtils.colorize("&6" + headLocation.getNameOrUuid()));
            }
        } else {
            if (sender instanceof Player) {
                String hover = MessageUtils.colorize(registry.getLanguageService().message("Chat.LineWorldNotFound")
                        .replace("%world%", headLocation.getConfigWorldName()));

                msg.setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, new Text(hover)));
                cpu.addLine(msg, space);
            } else {
                sender.sendMessage(MessageUtils.colorize("&c&o" + headLocation.getNameOrUuid()));
            }
        }
    }

    private void addChargedHeadLine(ChatPageUtils cpu, HeadLocation headLocation, TextComponent msg, TextComponent space) {
        String hover = LocationUtils.parseLocationPlaceholders(registry.getLanguageService().message("Chat.LineCoordinate"), headLocation.getLocation());

        msg.setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, new Text(hover)));

        TextComponent del = new TextComponent(registry.getLanguageService().message("Chat.Box.Remove"));
        del.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/headblocks remove " + headLocation.getUuid()));
        del.setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, new Text(registry.getLanguageService().message("Chat.Hover.Remove"))));

        TextComponent tp = new TextComponent(registry.getLanguageService().message("Chat.Box.Teleport"));

        if (headLocation.getLocation().getWorld() != null) {
            tp.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/headblocks tp " + headLocation.getLocation().getWorld().getName() + " " + (headLocation.getLocation().getX() + 0.5) + " " + (headLocation.getLocation().getY() + 1) + " " + (headLocation.getLocation().getZ() + 0.5 + " 0.0 90.0")));
        }

        tp.setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, new Text(registry.getLanguageService().message("Chat.Hover.Teleport"))));

        cpu.addLine(del, space, tp, space, msg, space);
    }

    @Override
    public ArrayList<String> tabComplete(CommandSender sender, String[] args) {
        if (args.length == 2) {
            return registry.getHuntService().getHuntNames().stream()
                    .filter(name -> name.toLowerCase().startsWith(args[1].toLowerCase()))
                    .collect(Collectors.toCollection(ArrayList::new));
        }
        return new ArrayList<>();
    }
}
