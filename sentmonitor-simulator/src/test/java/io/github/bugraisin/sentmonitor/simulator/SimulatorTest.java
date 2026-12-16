package io.github.bugraisin.sentmonitor.simulator;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SimulatorTest {
    @Test
    void realLogEventsAreFilteredGroupedAndRedacted() {
        var store = Simulator.run();
        var issues = store.snapshot();
        assertEquals(0, store.dropped());
        assertEquals(2, issues.size());
        var error = issues.getFirst();
        assertEquals("S-07", error.key().sensorId());
        assertEquals(10_000, error.occurrences());
        assertEquals(3, error.samples().size());
        assertTrue(error.samples().getFirst().exception().contains("[redacted]"));
        assertFalse(issues.toString().contains("synthetic-value"));
        assertNull(issues.getLast().key().sensorId());
        assertEquals(1, issues.getLast().occurrences());
    }
}
