package fr.aerwyn81.headblocks.commands.list;

import fr.aerwyn81.headblocks.HeadBlocks;
import org.bukkit.Bukkit;
import org.bukkit.Server;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.PluginDescriptionFile;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class VersionTest {

    @Test
    @SuppressWarnings("deprecation")
    void perform_showsThePluginAndServerVersions() {
        var plugin = mock(HeadBlocks.class);
        var description = mock(PluginDescriptionFile.class);
        when(plugin.getDescription()).thenReturn(description);
        when(description.getVersion()).thenReturn("3.6.0");
        var server = mock(Server.class);
        when(server.getVersion()).thenReturn("git-Paper-74");
        var sender = mock(CommandSender.class);

        try (var headBlocks = mockStatic(HeadBlocks.class); var bukkit = mockStatic(Bukkit.class)) {
            headBlocks.when(HeadBlocks::getInstance).thenReturn(plugin);
            bukkit.when(Bukkit::getBukkitVersion).thenReturn("26.1.2-R0.1-SNAPSHOT");
            bukkit.when(Bukkit::getServer).thenReturn(server);

            new Version().perform(sender, new String[]{"version"});
        }

        var message = ArgumentCaptor.forClass(String.class);
        verify(sender).sendMessage(message.capture());
        assertThat(message.getValue())
                .contains("version: §e3.6.0")
                .contains("Running on: §e26.1.2-R0.1-SNAPSHOT §8§o(git-Paper-74)");
    }

    @Test
    void tabComplete_suggestsNothing() {
        assertThat(new Version().tabComplete(mock(CommandSender.class), new String[]{"version", ""})).isEmpty();
    }
}
