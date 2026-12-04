package fr.aerwyn81.headblocks.hooks.visual;

import fr.aerwyn81.headblocks.data.head.visual.HeadContent;
import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.mockito.Mockito.*;

class VisualProviderHookTest {

    private final VisualProviderHook hook = mock(VisualProviderHook.class, CALLS_REAL_METHODS);

    @Test
    void isAvailable_followsTheProviderPlugin() {
        doReturn("Citizens").when(hook).pluginName();
        var pluginManager = mock(PluginManager.class);
        when(pluginManager.isPluginEnabled("Citizens")).thenReturn(true, false);

        try (var bukkit = mockStatic(Bukkit.class)) {
            bukkit.when(Bukkit::getPluginManager).thenReturn(pluginManager);

            assertThat(hook.isAvailable()).isTrue();
            assertThat(hook.isAvailable()).isFalse();
        }
    }

    @Test
    void defaults_needNoSetupAndRenderOneBlockHigh() {
        var plugin = mock(Plugin.class);

        assertThat(hook.isReady()).isTrue();
        assertThatNoException().isThrownBy(() -> hook.register(plugin, () -> {
        }));
        assertThatNoException().isThrownBy(() -> hook.listenInteractions(plugin, mock(HeadEntityInteractions.class)));
        assertThat(hook.height(HeadContent.head("texture"), null, List.of())).isEqualTo(1.0);
        verifyNoInteractions(plugin);
    }
}
