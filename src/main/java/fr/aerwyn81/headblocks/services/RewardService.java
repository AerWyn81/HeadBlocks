package fr.aerwyn81.headblocks.services;

import fr.aerwyn81.headblocks.data.HeadLocation;
import fr.aerwyn81.headblocks.data.TieredReward;
import fr.aerwyn81.headblocks.data.hunt.HuntConfig;
import fr.aerwyn81.headblocks.data.hunt.setting.HuntConfigKeys;
import fr.aerwyn81.headblocks.utils.bukkit.CommandDispatcher;
import fr.aerwyn81.headblocks.utils.bukkit.PlayerUtils;
import fr.aerwyn81.headblocks.utils.scheduler.SchedulerAdapter;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

public class RewardService {

    private final PlaceholdersService placeholdersService;
    private final SchedulerAdapter scheduler;
    private final CommandDispatcher cmdDispatcher;

    // --- Constructor ---

    public RewardService(PlaceholdersService placeholdersService, SchedulerAdapter scheduler,
                         CommandDispatcher cmdDispatcher) {
        this.placeholdersService = placeholdersService;
        this.scheduler = scheduler;
        this.cmdDispatcher = cmdDispatcher;
    }

    // --- Instance methods ---

    public void giveReward(Player p, List<UUID> playerHeads, HeadLocation headLocation, HuntConfig huntConfig) {
        giveReward(p, playerHeads, headLocation, huntConfig, null);
    }

    public void giveReward(Player p, List<UUID> playerHeads, HeadLocation headLocation, HuntConfig huntConfig, String huntId) {
        UnaryOperator<String> parser = text -> placeholdersService.parse(p.getName(), p.getUniqueId(), headLocation, text, huntId);
        TieredReward tieredReward = findTieredReward(huntConfig::getTieredRewards, playerHeads);
        if (tieredReward != null) {
            List<String> messages = tieredReward.messages();
            if (!messages.isEmpty()) {
                p.sendMessage(placeholdersService.parse(p, headLocation, messages, huntId));
            }

            scheduler.runTaskLater(() -> runTieredReward(p, tieredReward, parser), 1L);
        }

        if (!huntConfig.get(HuntConfigKeys.PREVENT_MESSAGES_ON_TIER) || tieredReward == null) {
            List<String> messages = huntConfig.getHeadClickMessages();
            if (!messages.isEmpty()) {
                p.sendMessage(placeholdersService.parse(p, headLocation, messages, huntId));
            }
        }

        if (huntConfig.get(HuntConfigKeys.PREVENT_COMMANDS_ON_TIER) && tieredReward != null) {
            return;
        }

        var isRandomCommand = huntConfig.get(HuntConfigKeys.HEAD_CLICK_RANDOMIZE_COMMANDS);
        var headClickCommands = huntConfig.getHeadClickCommands();

        if (headClickCommands.isEmpty()) {
            return;
        }

        runHeadClickCommands(headClickCommands, isRandomCommand, parser);
    }

    private static TieredReward findTieredReward(Supplier<List<TieredReward>> tieredRewards, List<UUID> playerHeads) {
        if (tieredRewards.get().isEmpty()) {
            return null;
        }

        return tieredRewards.get().stream()
                .filter(t -> t.level() == playerHeads.size())
                .findFirst()
                .orElse(null);
    }

    private void runTieredReward(Player p, TieredReward tieredReward, UnaryOperator<String> parser) {
        List<String> tieredCommands = tieredReward.commands();
        if (!tieredCommands.isEmpty()) {
            if (tieredReward.isRandom()) {
                String randomCommand = tieredCommands.get(ThreadLocalRandom.current().nextInt(tieredCommands.size()));
                scheduler.runTaskLater(() -> dispatchParsed(randomCommand, parser), 1L);
            } else {
                tieredCommands.forEach(command -> dispatchParsed(command, parser));
            }
        }

        List<String> broadcastMessages = tieredReward.broadcastMessages();
        if (!broadcastMessages.isEmpty()) {
            for (String message : broadcastMessages) {
                p.getServer().broadcastMessage(parser.apply(message));
            }
        }
    }

    private void runHeadClickCommands(List<String> headClickCommands, boolean isRandomCommand, UnaryOperator<String> parser) {
        if (isRandomCommand) {
            String randomCommand = headClickCommands.get(ThreadLocalRandom.current().nextInt(headClickCommands.size()));
            scheduler.runTaskLater(() -> dispatchParsed(randomCommand, parser), 1L);
        } else {
            scheduler.runTaskLater(() -> headClickCommands.forEach(reward -> dispatchParsed(reward, parser)), 1L);
        }
    }

    private void dispatchParsed(String command, UnaryOperator<String> parser) {
        String parsedCommand = parser.apply(command);
        if (!parsedCommand.isBlank()) {
            cmdDispatcher.dispatchConsoleCommand(parsedCommand);
        }
    }

    public boolean hasPlayerSlotsRequired(Player player, List<UUID> playerHeads, HuntConfig huntConfig) {
        int slotsRequired = huntConfig.get(HuntConfigKeys.HEAD_CLICK_SLOTS_REQUIRED);

        if (slotsRequired != -1 && PlayerUtils.getEmptySlots(player) < slotsRequired) {
            return false;
        }

        if (huntConfig.getTieredRewards().isEmpty()) {
            return true;
        }

        var tieredReward = huntConfig.getTieredRewards().stream()
                .filter(t -> t.level() == playerHeads.size())
                .findFirst()
                .orElse(null);

        return tieredReward == null ||
                tieredReward.slotsRequired() == -1 || PlayerUtils.getEmptySlots(player) >= tieredReward.slotsRequired();
    }
}
