package fr.aerwyn81.headblocks.commands.list;

import fr.aerwyn81.headblocks.HeadBlocks;
import fr.aerwyn81.headblocks.ServiceRegistry;
import fr.aerwyn81.headblocks.hooks.HeadProviderHook;
import fr.aerwyn81.headblocks.services.HeadService;
import fr.aerwyn81.headblocks.services.HuntService;
import fr.aerwyn81.headblocks.services.LanguageService;
import fr.aerwyn81.headblocks.services.StorageService;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReloadCommandTest {

    @Mock
    private ServiceRegistry registry;

    @Mock
    private HeadService headService;

    @Mock
    private LanguageService languageService;

    @Mock
    private StorageService storageService;

    @Mock
    private CommandSender sender;

    private Reload command;

    @BeforeEach
    void setUp() {
        lenient().when(registry.getLanguageService()).thenReturn(languageService);
        lenient().when(registry.getStorageService()).thenReturn(storageService);
        lenient().when(registry.getHeadService()).thenReturn(headService);
        lenient().when(registry.getHuntService()).thenReturn(mock(HuntService.class));
        lenient().when(headService.getHeadProviders()).thenReturn(Collections.emptyMap());
        lenient().when(languageService.message("Messages.ReloadComplete")).thenReturn("Reload done");
        command = new Reload(registry);
    }

    @Test
    void perform_reloadsAndSendsMessage() {
        try (MockedStatic<HeadBlocks> hbStatic = mockStatic(HeadBlocks.class);
             MockedStatic<Bukkit> bukkitStatic = mockStatic(Bukkit.class)) {
            HeadBlocks plugin = mock(HeadBlocks.class);
            hbStatic.when(HeadBlocks::getInstance).thenReturn(plugin);
            lenient().when(plugin.getName()).thenReturn("HeadBlocks");

            HeadBlocks.isHeadDatabaseActive = false;

            bukkitStatic.when(Bukkit::getOnlinePlayers).thenReturn(Collections.emptyList());

            command.perform(sender, new String[]{"reload"});

            verify(plugin).reloadConfig();
            verify(registry).reload();
            verify(sender).sendMessage("Reload done");
            assertThat(HeadBlocks.isReloadInProgress).isFalse();
        }
    }

    @Test
    void perform_tellsAPlayerWhoseSelectedHuntDisappeared() {
        try (MockedStatic<HeadBlocks> hbStatic = mockStatic(HeadBlocks.class);
             MockedStatic<Bukkit> bukkitStatic = mockStatic(Bukkit.class)) {
            HeadBlocks plugin = mock(HeadBlocks.class);
            hbStatic.when(HeadBlocks::getInstance).thenReturn(plugin);
            Player dropped = mock(Player.class);
            Player kept = mock(Player.class);
            UUID droppedUuid = UUID.randomUUID();
            UUID keptUuid = UUID.randomUUID();
            when(dropped.getUniqueId()).thenReturn(droppedUuid);
            when(kept.getUniqueId()).thenReturn(keptUuid);
            bukkitStatic.when(Bukkit::getOnlinePlayers).thenReturn(List.of(dropped, kept));

            HuntService huntService = mock(HuntService.class);
            when(registry.getHuntService()).thenReturn(huntService);
            when(huntService.getSelectedHunt(droppedUuid)).thenReturn("event", "default");
            when(huntService.getSelectedHunt(keptUuid)).thenReturn("kept", "kept");
            when(languageService.message("Messages.HuntSelectionDropped")).thenReturn("Hunt %hunt% is gone");

            command.perform(sender, new String[]{"reload"});

            verify(dropped).sendMessage("Hunt event is gone");
            verify(kept, never()).sendMessage(anyString());
        }
    }

    @Test
    void perform_withOnlinePlayers_loadsPlayers() {
        try (MockedStatic<HeadBlocks> hbStatic = mockStatic(HeadBlocks.class);
             MockedStatic<Bukkit> bukkitStatic = mockStatic(Bukkit.class)) {
            HeadBlocks plugin = mock(HeadBlocks.class);
            hbStatic.when(HeadBlocks::getInstance).thenReturn(plugin);
            lenient().when(plugin.getName()).thenReturn("HeadBlocks");

            HeadBlocks.isHeadDatabaseActive = false;

            Player onlinePlayer = mock(Player.class);
            bukkitStatic.when(Bukkit::getOnlinePlayers).thenReturn(Collections.singletonList(onlinePlayer));

            command.perform(sender, new String[]{"reload"});

            verify(storageService).loadPlayers(any(Player[].class));
        }
    }

    @Test
    void perform_callsLoadTexturesOnAvailableProviders() {
        try (MockedStatic<HeadBlocks> hbStatic = mockStatic(HeadBlocks.class);
             MockedStatic<Bukkit> bukkitStatic = mockStatic(Bukkit.class)) {
            HeadBlocks plugin = mock(HeadBlocks.class);
            hbStatic.when(HeadBlocks::getInstance).thenReturn(plugin);
            lenient().when(plugin.getName()).thenReturn("HeadBlocks");

            HeadProviderHook availableProvider = mock(HeadProviderHook.class);
            when(availableProvider.isAvailable()).thenReturn(true);
            HeadProviderHook unavailableProvider = mock(HeadProviderHook.class);
            when(unavailableProvider.isAvailable()).thenReturn(false);

            Map<String, HeadProviderHook> providers = new LinkedHashMap<>();
            providers.put("hdb", availableProvider);
            providers.put("headdb", unavailableProvider);
            when(headService.getHeadProviders()).thenReturn(providers);

            bukkitStatic.when(Bukkit::getOnlinePlayers).thenReturn(Collections.emptyList());

            command.perform(sender, new String[]{"reload"});

            verify(availableProvider).loadTextures();
            verify(unavailableProvider, never()).loadTextures();
        }
    }

    @Test
    void tabComplete_returnsEmpty() {
        assertThat(command.tabComplete(sender, new String[]{"reload"})).isEmpty();
    }
}
