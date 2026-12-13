package fr.aerwyn81.headblocks.data.hunt;

import fr.aerwyn81.headblocks.services.ConfigService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.lenient;

@ExtendWith(MockitoExtension.class)
class HuntSettingsTest {

    @Mock
    private ConfigService configService;

    @Test
    void values_areKeptInTheirRange() {
        var settings = new HuntSettings(true, -3, 9, 500);

        assertThat(settings.revealDistance()).isZero();
        assertThat(settings.hintDistance()).isEqualTo(HuntSettings.MAX_DISTANCE);
        assertThat(settings.melodySpeed()).isEqualTo(HuntSettings.MAX_MELODY_SPEED);
        assertThat(new HuntSettings(false, 0, 0.01, 0).melodySpeed()).isEqualTo(HuntSettings.MIN_MELODY_SPEED);
    }

    @Test
    void melodySpeed_isRoundedToTheHundredth() {
        assertThat(new HuntSettings(false, 0, 1.0, 0).withMelodySpeed(1.0 + 0.05 + 0.05 + 0.05).melodySpeed()).isEqualTo(1.15);
    }

    @Test
    void of_readsTheEffectiveValues() {
        lenient().when(configService.renderingRevealDistance()).thenReturn(3);
        lenient().when(configService.headClickMelodySpeed()).thenReturn(1.5);
        lenient().when(configService.hintDistanceBlocks()).thenReturn(12);

        var settings = HuntSettings.of(new HuntConfig(configService));

        assertThat(settings).isEqualTo(new HuntSettings(false, 3, 1.5, 12));
    }

    @Test
    void of_hintsOff_showsZero() {
        var config = new HuntConfig(configService);
        config.setHintsEnabled(false);
        config.setHintDistance(8);

        assertThat(HuntSettings.of(config).hintDistance()).isZero();
    }

    @Test
    void applyTo_writesEveryOverride() {
        var config = new HuntConfig(configService);

        new HuntSettings(true, 4, 0.75, 10).applyTo(config);

        assertThat(config.isSpinEnabled()).isTrue();
        assertThat(config.getRevealDistance()).isEqualTo(4);
        assertThat(config.getHeadClickMelodySpeed()).isEqualTo(0.75);
        assertThat(config.isHintsEnabled()).isTrue();
        assertThat(config.getHintDistance()).isEqualTo(10);
    }

    @Test
    void applyTo_zeroHintDistance_turnsTheHintsOff() {
        var config = new HuntConfig(configService);

        new HuntSettings(false, 0, 1, 0).applyTo(config);

        assertThat(config.isHintsEnabled()).isFalse();
        assertThat(config.hasHintDistance()).isFalse();
    }
}
