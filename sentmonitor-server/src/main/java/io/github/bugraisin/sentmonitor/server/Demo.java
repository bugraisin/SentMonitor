package io.github.bugraisin.sentmonitor.server;

import io.github.bugraisin.sentmonitor.core.IssueStore;
import io.github.bugraisin.sentmonitor.core.IssueStore.*;
import java.io.IOException;
import java.util.*;

final class Demo {
    record Scenario(String service, String sensor, String title, String exception, String frame, Severity level) {
        Issue sample(long time, int count) {
            var store = new IssueStore("demo", service, 1, 3, List.of());
            Throwable cause = exception.isEmpty() ? null : new IllegalArgumentException(exception);
            if (cause != null) cause.setStackTrace(new StackTraceElement[] {
                new StackTraceElement("demo." + frame, "parse", frame + ".java", 48),
                new StackTraceElement("demo.Adapter", "onMessage", "Adapter.java", 72)
            });
            for (int i = 0; i < count; i++) store.record(time, level, sensor, title, cause);
            return store.snapshot().getFirst();
        }
    }

    static final List<Scenario> cases = List.of(
        new Scenario("track-adapter", "S-07", "Failed to parse incoming track", "Unexpected track length", "TrackParser", Severity.ERROR),
        new Scenario("video-adapter", "S-12", "Socket read timed out", "", "", Severity.ERROR),
        new Scenario("ais-adapter", "S-03", "Invalid message checksum", "Checksum mismatch", "AisParser", Severity.WARN),
        new Scenario("track-adapter", null, "Kafka publish timeout", "", "", Severity.ERROR),
        new Scenario("video-adapter", "S-09", "Frame queue near capacity", "", "", Severity.WARN),
        new Scenario("ais-adapter", "S-01", "Unsupported payload format", "Unknown format", "MessageParser", Severity.ERROR),
        new Scenario("track-adapter", "S-04", "Duplicate track identifier", "", "", Severity.WARN),
        new Scenario("video-adapter", "S-06", "Incomplete video frame", "", "", Severity.WARN),
        new Scenario("ais-adapter", "S-11", "Input stream interrupted", "", "", Severity.ERROR),
        new Scenario("track-adapter", "S-14", "Delayed position update", "", "", Severity.WARN),
        new Scenario("video-adapter", "S-15", "Connection closed by peer", "", "", Severity.ERROR),
        new Scenario("ais-adapter", "S-05", "Missing message field", "", "", Severity.WARN)
    );

    static void seed(Ledger ledger) throws IOException {
        long now = System.currentTimeMillis();
        Random random = new Random(42);
        var samples = new ArrayList<Issue>();
        for (int minute = 59; minute >= 0; minute--) {
            int peak = (int) (12 * Math.pow(Math.sin(minute * 0.19), 6));
            for (int i = 0; i < cases.size(); i++) {
                if (minute != 59 && (minute < i || random.nextInt(4) != 0)) continue;
                samples.add(cases.get(i).sample(now - minute * 60000L, 1 + random.nextInt(5 + peak)));
            }
        }
        for (int start = 0; start < samples.size(); start += 100)
            ledger.ingest(new Ledger.Batch(UUID.randomUUID(), samples.subList(start, Math.min(start+100, samples.size()))));
        ledger.change(1005, Ledger.Status.ACKNOWLEDGED);
        ledger.change(1007, Ledger.Status.ACKNOWLEDGED);
        ledger.change(1011, Ledger.Status.RESOLVED);
        ledger.change(1012, Ledger.Status.RESOLVED);
    }

    static void tick(Ledger ledger) throws IOException {
        var random = java.util.concurrent.ThreadLocalRandom.current();
        var sample = cases.get(random.nextInt(6)).sample(System.currentTimeMillis(), random.nextInt(1, 6));
        ledger.ingest(new Ledger.Batch(UUID.randomUUID(), List.of(sample)));
    }

    static void burst(Ledger ledger) throws IOException {
        var sample = cases.getFirst().sample(System.currentTimeMillis(), 10000);
        ledger.ingest(new Ledger.Batch(UUID.randomUUID(), List.of(sample)));
    }
}
