package fr.aerwyn81.headblocks.services.gui.types.settings;

import fr.aerwyn81.headblocks.ServiceRegistry;
import fr.aerwyn81.headblocks.data.TieredReward;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.lenient;

@ExtendWith(MockitoExtension.class)
class TieredRewardsGuiTest {

    @Mock
    private ServiceRegistry registry;
    @Mock
    private Player player;

    private TieredRewardsGui gui;

    @BeforeEach
    void setUp() {
        lenient().when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        gui = new TieredRewardsGui(registry);
        gui.begin(player, List.of(new TieredReward(5, List.of("five"), List.of(), List.of(), -1, false)),
                ignored -> {
                }, ignored -> {
                });
    }

    @Test
    void addTier_addsAnEmptyTierInLevelOrder() {
        assertThat(gui.addTier(player, " 3 ")).isEqualTo(3);

        assertThat(gui.tiersOf(player)).extracting(TieredReward::level).containsExactly(3, 5);
        var added = gui.tiersOf(player).getFirst();
        assertThat(added.messages()).isEmpty();
        assertThat(added.slotsRequired()).isEqualTo(-1);
    }

    @Test
    void addTier_refusesAnExistingOrInvalidLevel() {
        assertThat(gui.addTier(player, "5")).isNull();
        assertThat(gui.addTier(player, "0")).isNull();
        assertThat(gui.addTier(player, "ten")).isNull();

        assertThat(gui.tiersOf(player)).extracting(TieredReward::level).containsExactly(5);
    }
}
