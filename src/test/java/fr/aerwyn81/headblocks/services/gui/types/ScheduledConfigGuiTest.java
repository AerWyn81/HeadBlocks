package fr.aerwyn81.headblocks.services.gui.types;

import fr.aerwyn81.headblocks.ServiceRegistry;
import fr.aerwyn81.headblocks.data.hunt.behavior.schedule.RangeScheduleMode;
import fr.aerwyn81.headblocks.data.hunt.behavior.schedule.SlotsScheduleMode;
import fr.aerwyn81.headblocks.data.hunt.behavior.schedule.TimeSlot;
import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class ScheduledConfigGuiTest {

    private final ScheduledConfigGui gui = new ScheduledConfigGui(mock(ServiceRegistry.class));
    private final UUID player = UUID.randomUUID();
    private final TimeSlot evening = new TimeSlot(List.of(DayOfWeek.MONDAY), LocalTime.of(18, 0), LocalTime.of(19, 0));

    @Test
    void slotsOfAnotherMode_areNotKeptInARange() {
        gui.prefill(player, new SlotsScheduleMode(List.of(evening), null, null));

        gui.selectMode(player, "range");

        assertThat(((RangeScheduleMode) gui.buildScheduleMode(player, "range")).slots()).isEmpty();
    }

    @Test
    void slotsOfTheSameMode_areKept() {
        gui.prefill(player, new RangeScheduleMode(null, null, List.of(evening)));

        gui.selectMode(player, "range");

        assertThat(((RangeScheduleMode) gui.buildScheduleMode(player, "range")).slots()).containsExactly(evening);
    }
}
