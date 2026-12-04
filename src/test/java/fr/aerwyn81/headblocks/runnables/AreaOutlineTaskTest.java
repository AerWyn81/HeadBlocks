package fr.aerwyn81.headblocks.runnables;

import fr.aerwyn81.headblocks.ServiceRegistry;
import org.junit.jupiter.api.Test;

import static org.mockito.Mockito.*;

class AreaOutlineTaskTest {

    @Test
    void run_drawsTheOutlinesOfTheAreaBeingEdited() {
        var registry = mock(ServiceRegistry.class, RETURNS_DEEP_STUBS);

        new AreaOutlineTask(registry).run();

        verify(registry.getGuiService().getRequirementsGui().getAreaEditor()).renderOutlines();
    }
}
