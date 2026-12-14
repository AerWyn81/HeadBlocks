package fr.aerwyn81.headblocks.data.hunt;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class HuntSettingsTest {

    @Test
    void distances_areKeptInTheirRange() {
        assertThat(HuntSettings.clampDistance(-3)).isZero();
        assertThat(HuntSettings.clampDistance(500)).isEqualTo(HuntSettings.MAX_DISTANCE);
        assertThat(HuntSettings.clampDistance(12)).isEqualTo(12);
    }

    @Test
    void melodySpeed_isKeptInItsRange() {
        assertThat(HuntSettings.clampMelodySpeed(9)).isEqualTo(HuntSettings.MAX_MELODY_SPEED);
        assertThat(HuntSettings.clampMelodySpeed(0.01)).isEqualTo(HuntSettings.MIN_MELODY_SPEED);
        assertThat(HuntSettings.clampMelodySpeed(1.5)).isEqualTo(1.5);
    }
}
