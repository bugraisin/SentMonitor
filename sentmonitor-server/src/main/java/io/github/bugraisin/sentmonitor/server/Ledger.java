package io.github.bugraisin.sentmonitor.server;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.ReplaceOptions;
import org.bson.Document;
import io.github.bugraisin.sentmonitor.core.IssueStore.*;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import static java.nio.file.StandardCopyOption.*;

/** Single-process local storage. Commit a complete next state before exposing it to readers. */
final class Ledger {
    enum Status { OPEN, ACKNOWLEDGED, RESOLVED }
    record Change(long at, Status status) {}
    record Entry(int id, Issue issue, Status status, Map<Long, Long> minutes, List<Change> history) {
        Entry {
            if (history == null) history = List.of();
        }
    }

    private static List<Change> history(Entry prior, Status next) {
        if (prior != null && prior.status() == next) return prior.history();
        var events = new ArrayList<Change>();
        if (prior != null) events.addAll(prior.history());
        events.add(new Change(System.currentTimeMillis(), next));
        if (events.size() > 25) events.removeFirst();
        return List.copyOf(events);
    }
    record State(List<Entry> entries, List<UUID> batches) {}
    record Batch(UUID id, List<Issue> issues) {}
    private final ObjectMapper mapper = new ObjectMapper();
    private final Path path;
    private final MongoCollection<Document> collection;
    private State state;

    Ledger(Path path) throws IOException {
        collection = null;
        this.path = path.toAbsolutePath();
        Files.createDirectories(this.path.getParent());
        state = Files.exists(path) ? mapper.readValue(path.toFile(), State.class)
                : new State(List.of(), List.of());
    }

    Ledger(MongoCollection<Document> collection) throws IOException {
        path = null;
        this.collection = collection;
        var saved = collection.find(new Document("_id", "local")).first();
        if (saved == null) state = new State(List.of(), List.of());
        else {
            saved.remove("_id");
            state = mapper.readValue(saved.toJson(), State.class);
        }
    }

    synchronized List<Entry> entries() { return List.copyOf(state.entries()); }

    private void commit(State next) throws IOException {
        if (collection != null) {
            byte[] data = mapper.writeValueAsBytes(next);
            if (data.length > 8_000_000) throw new IllegalStateException("Local snapshot full");
            var doc = Document.parse(new String(data, java.nio.charset.StandardCharsets.UTF_8));
            collection.replaceOne(new Document("_id", "local"), doc.append("_id", "local"),
                    new ReplaceOptions().upsert(true));
            state = next;
            return;
        }
        Path tmp = path.resolveSibling(path.getFileName() + ".tmp");
        mapper.writeValue(tmp.toFile(), next);
        Files.move(tmp, path, ATOMIC_MOVE, REPLACE_EXISTING);
        state = next;
    }

    synchronized boolean change(int id, Status status) throws IOException {
        var entries = new ArrayList<>(state.entries());
        for (int i = 0; i < entries.size(); i++) {
            Entry e = entries.get(i);
            if (e.id() == id) {
                entries.set(i, new Entry(id, e.issue(), status, e.minutes(), history(e, status)));
                commit(new State(entries, state.batches()));
                return true;
            }
        }
        return false;
    }

    private static boolean valid(Issue i) {
        return i != null && i.key() != null && i.key().service() != null && !i.key().service().isBlank()
                && i.key().environment() != null && !i.key().environment().isBlank()
                && i.key().fingerprint() != null && !i.key().fingerprint().isBlank()
                && i.severity() != null && i.firstSeen() >= 0 && i.firstSeen() <= i.lastSeen()
                && i.lastSeen() <= System.currentTimeMillis() + 60000
                && i.occurrences() > 0 && i.occurrences() <= Integer.MAX_VALUE
                && i.samples() != null && !i.samples().isEmpty() && i.samples().size() <= 3
                && i.samples().stream().allMatch(s -> s != null && s.message() != null && s.exception() != null
                        && s.frames() != null && s.frames().size() <= 8 && s.frames().stream().noneMatch(Objects::isNull));
    }

    synchronized void ingest(Batch batch) throws IOException {
        if (batch.id() == null || batch.issues() == null || batch.issues().isEmpty()
                || batch.issues().size() > 100 || !batch.issues().stream().allMatch(Ledger::valid))
            throw new IllegalArgumentException();
        if (state.batches().contains(batch.id())) return;

        var next = new LinkedHashMap<Key, Entry>();
        for (Entry e : state.entries()) next.put(e.issue().key(), e);
        for (Issue incoming : batch.issues()) {
            Entry old = next.get(incoming.key());
            if (old == null && next.size() >= 500) throw new IllegalStateException("Issue capacity reached");
            var minutes = new TreeMap<Long, Long>();
            if (old != null) minutes.putAll(old.minutes());
            minutes.merge(incoming.lastSeen() / 60000, incoming.occurrences(), Long::sum);
            minutes.headMap(System.currentTimeMillis() / 60000 - 59).clear();
            Status status = Status.OPEN;
            int id = 1001 + next.size();
            Issue issue = incoming;
            if (old != null) {
                id = old.id();
                Issue before = old.issue();
                if (old.status() != Status.RESOLVED || incoming.lastSeen() <= before.lastSeen())
                    status = old.status();
                boolean newer = incoming.lastSeen() >= before.lastSeen();
                issue = new Issue(before.key(), before.severity() == Severity.ERROR ? Severity.ERROR : incoming.severity(),
                        before.occurrences() + incoming.occurrences(), Math.min(before.firstSeen(), incoming.firstSeen()),
                        Math.max(before.lastSeen(), incoming.lastSeen()), newer ? incoming.samples() : before.samples());
            }
            next.put(incoming.key(), new Entry(id, issue, status, minutes, history(old, status)));
        }
        var ids = new ArrayList<>(state.batches());
        ids.add(batch.id());
        if (ids.size() > 512) ids.removeFirst();
        commit(new State(List.copyOf(next.values()), ids));
    }
}
