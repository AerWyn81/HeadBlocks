package fr.aerwyn81.headblocks.services;

import fr.aerwyn81.headblocks.ServiceRegistry;
import fr.aerwyn81.headblocks.data.hunt.HBHunt;
import fr.aerwyn81.headblocks.data.hunt.HuntConfig;
import fr.aerwyn81.headblocks.utils.bukkit.PluginProvider;
import org.bukkit.Location;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class HologramServiceTest {

    @Mock
    private ConfigService configService;

    @Mock
    private HuntService huntService;

    @Mock
    private PluginProvider pluginProvider;

    @Mock
    private HeadService headService;

    @Mock
    private ServiceRegistry registry;

    private HologramService service;

    @BeforeEach
    void setUp() {
        lenient().when(configService.hologramPlugin()).thenReturn("DEFAULT");
        lenient().when(headService.getHeadLocations()).thenReturn(List.of());
        service = new HologramService(configService, huntService, pluginProvider, null);
        service.setHeadService(headService);
        service.setServiceRegistry(registry);
    }

    private HBHunt huntWithHolograms(boolean enabled) {
        var config = mock(HuntConfig.class);
        lenient().when(config.isHologramsEnabled()).thenReturn(enabled);
        var hunt = mock(HBHunt.class);
        lenient().when(hunt.getConfig()).thenReturn(config);
        return hunt;
    }

    @Test
    void load_hologramsOffEverywhere_staysDisabled() {
        var hunt = huntWithHolograms(false);
        when(configService.hologramsEnabled()).thenReturn(false);
        when(huntService.getAllHunts()).thenReturn(List.of(hunt));

        service.load();

        assertThat(service.isEnabled()).isFalse();
    }

    @Test
    void load_hologramsOffInConfigButOnInAHunt_isEnabled() {
        var without = huntWithHolograms(false);
        var with = huntWithHolograms(true);
        when(configService.hologramsEnabled()).thenReturn(false);
        when(huntService.getAllHunts()).thenReturn(List.of(without, with));

        service.load();

        assertThat(service.isEnabled()).isTrue();
    }

    @Test
    void load_hologramsOnInConfig_isEnabled() {
        when(configService.hologramsEnabled()).thenReturn(true);

        service.load();

        assertThat(service.isEnabled()).isTrue();
    }

    @Test
    void advancedHologram_ofAHuntWithoutHolograms_isNotCreated() {
        when(configService.hologramsEnabled()).thenReturn(true);
        when(configService.hologramPlugin()).thenReturn("ADVANCED");
        when(pluginProvider.isPacketEventsActive()).thenReturn(true);
        service.load();

        service.createHolograms(mock(Location.class), huntWithHolograms(false).getConfig());

        verify(configService, never()).hologramsHeightAboveHead();
    }
}
