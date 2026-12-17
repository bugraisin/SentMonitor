package io.github.bugraisin.sentmonitor.server;

import io.github.bugraisin.sentmonitor.core.IssueStore;
import java.nio.file.Path;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class LedgerTest {
    @TempDir Path tmp;
    static IssueStore.Issue event(long time, int count) {
        var store = new IssueStore("test", "adapter", 1, 3, List.of());
        for (int i = 0; i < count; i++) store.record(time, IssueStore.Severity.ERROR, "sensor", "failure", null);
        return store.snapshot().getFirst();
    }

    @Test void retriesAndReopeningSurviveRestarts() throws Exception {
        var file = tmp.resolve("store.json");
        Ledger db = new Ledger(file);
        var batch = new Ledger.Batch(UUID.randomUUID(), List.of(event(50, 5)));
        db.ingest(batch);
        db.change(1001, Ledger.Status.RESOLVED);
        db = new Ledger(file);
        db.ingest(batch);
        assertEquals(Ledger.Status.RESOLVED, db.entries().getFirst().status());
        db.ingest(new Ledger.Batch(UUID.randomUUID(), List.of(event(51, 4))));
        var e = db.entries().getFirst();
        assertEquals(9, e.issue().occurrences());
        assertEquals(Ledger.Status.OPEN, e.status());
        assertEquals(List.of(Ledger.Status.OPEN, Ledger.Status.RESOLVED, Ledger.Status.OPEN),
                new Ledger(file).entries().getFirst().history().stream().map(Ledger.Change::status).toList());
    }

    @Test void invalidBatchDoesNotPartiallyCommit() throws Exception {
        Ledger db = new Ledger(tmp.resolve("store.json"));
        var items = new ArrayList<IssueStore.Issue>();
        items.add(event(50, 5));
        items.add(null);
        assertThrows(IllegalArgumentException.class, () -> db.ingest(new Ledger.Batch(UUID.randomUUID(), items)));
        assertTrue(db.entries().isEmpty());
    }
}
