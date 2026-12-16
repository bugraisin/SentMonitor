package io.github.bugraisin.sentmonitor.core;

import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import static io.github.bugraisin.sentmonitor.core.IssueStore.Severity.*;
import static org.junit.jupiter.api.Assertions.*;

class IssueStoreTest {
    private final IssueStore store = new IssueStore("dev", "source", 3, 2, List.of("sensitive"));

    @Test
    void groupsBySensorWithoutGuessingMissingIdentity() {
        for (String id : List.of("A", "B", " ")) {
            store.record(1, ERROR, id, "timeout", null);
        }
        store.record(2, ERROR, null, "timeout", null);
        var issues = store.snapshot();
        assertEquals(3, issues.size());
        assertNull(issues.getLast().key().sensorId());
        assertEquals(2, issues.getLast().occurrences());
    }

    @Test
    void burstFromMultipleThreadsPreservesCountsAndTimestampRange() {
        IntStream.range(0, 10000).parallel().forEach(i ->
                store.record(i, i == 7 ? ERROR : WARN, "A", "requestId=" + i, null));
        var issue = store.snapshot().getFirst();
        assertEquals(10000, issue.occurrences());
        assertEquals(0, issue.firstSeen());
        assertEquals(9999, issue.lastSeen());
        assertEquals(ERROR, issue.severity());
        assertEquals(2, issue.samples().size());
    }

    @Test
    void capacityRejectsNewKeysButKeepsExistingCounters() {
        for (int code : List.of(400, 403, 404, 500, 400)) {
            store.record(1, ERROR, "A", "HTTP " + code, null);
        }
        assertEquals(3, store.snapshot().size());
        assertEquals(1, store.dropped());
        assertEquals(2, store.snapshot().getFirst().occurrences());
    }

    @Test
    void masksConfiguredValuesAndBoundsTextBeforeRetention() {
        store.record(0, WARN, "A", "sensitive" + "x".repeat(2000), new Exception("sensitive"));
        var sample = store.snapshot().getFirst().samples().getFirst();
        assertFalse(sample.toString().contains("sensitive"));
        assertEquals(1024, sample.message().length());
        assertTrue(sample.frames().size() <= 8);
    }

    @Test
    void invalidLimitsAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> new IssueStore("dev", "app", 0, 2, List.of()));
    }
}
