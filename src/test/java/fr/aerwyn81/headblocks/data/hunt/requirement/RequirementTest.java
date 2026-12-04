package fr.aerwyn81.headblocks.data.hunt.requirement;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class RequirementTest {

    @Test
    void aRequirementIsCompleteByDefault() {
        var requirement = mock(Requirement.class, CALLS_REAL_METHODS);

        assertThat(requirement.isComplete()).isTrue();
    }
}
