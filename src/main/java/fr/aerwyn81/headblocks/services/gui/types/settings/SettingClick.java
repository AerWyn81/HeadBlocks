package fr.aerwyn81.headblocks.services.gui.types.settings;

import fr.aerwyn81.headblocks.ServiceRegistry;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;

import java.util.List;
import java.util.function.Consumer;

public record SettingClick<T>(ServiceRegistry registry, Player player, String huntId, boolean draft, ClickType click,
                              T current, Consumer<T> apply, Consumer<T> save, Runnable reopen, List<String> hints) {

    public SettingClick(ServiceRegistry registry, Player player, String huntId, boolean draft, ClickType click,
                        T current, Consumer<T> apply, Consumer<T> save, Runnable reopen) {
        this(registry, player, huntId, draft, click, current, apply, save, reopen, List.of());
    }

    public void prompt(String message, Consumer<String> onInput) {
        registry.getChatPromptService().prompt(player, message, onInput, p -> reopen.run());
        hints.forEach(player::sendMessage);
    }
}
