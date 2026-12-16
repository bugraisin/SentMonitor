package io.github.bugraisin.sentmonitor.core;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;

/** One in-memory aggregation window for a single service and environment. */
public final class IssueStore {
    public enum Severity { WARN, ERROR }
    public record Key(String environment, String service, String sensorId, String fingerprint) {}
    public record Sample(long timestamp, String message, String exception, List<String> frames) {}
    public record Issue(Key key, Severity severity, long occurrences, long firstSeen,
                        long lastSeen, List<Sample> samples) {}

    private static final Pattern VARIABLE_ID = Pattern.compile(
            "(?i)\\b((?:message|request|track)[ _-]?id[ =:#]+)\\d+\\b");
    private final Map<Key, Bucket> buckets = new LinkedHashMap<>();
    private final String environment;
    private final String service;
    private final int capacity;
    private final int sampleLimit;
    private final List<String> sensitiveValues;
    private long dropped;

    public IssueStore(String environment, String service, int capacity, int sampleLimit,
                      List<String> sensitiveValues) {
        if (environment.isBlank() || service.isBlank() || capacity < 1 || sampleLimit < 1
                || sensitiveValues.stream().anyMatch(String::isBlank)) {
            throw new IllegalArgumentException("Invalid issue store configuration");
        }
        this.sensitiveValues = List.copyOf(sensitiveValues);
        this.environment = clean(environment);
        this.service = clean(service);
        this.capacity = capacity;
        this.sampleLimit = sampleLimit;
    }

    public void record(long timestamp, Severity severity, String sensorId, String message, Throwable error) {
        Objects.requireNonNull(severity);
        String sensor = sensorId == null || sensorId.isBlank() ? null : clean(sensorId.strip());
        String text = clean(message);
        String type = error == null ? "" : error.getClass().getName();
        List<String> frames = error == null ? List.of() :
                java.util.Arrays.stream(error.getStackTrace()).limit(8)
                        .map(frame -> clean(frame.toString())).toList();
        String normalized = VARIABLE_ID.matcher(text).replaceAll("$1{id}");
        String fingerprint = fingerprint(type, normalized, frames.isEmpty() ? "" : frames.getFirst());
        String exception = error == null ? "" : clean(type + ": " + error.getMessage());
        add(new Key(environment, service, sensor, fingerprint), severity,
                new Sample(timestamp, text, exception, frames));
    }

    private String clean(String value) {
        String result = Objects.toString(value, "");
        for (String sensitive : sensitiveValues) {
            result = result.replace(sensitive, "[redacted]");
        }
        return result.length() > 1024 ? result.substring(0, 1024) : result;
    }

    private static String fingerprint(String... fields) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            for (String field : fields) {
                byte[] bytes = field.getBytes(StandardCharsets.UTF_8);
                digest.update((byte) (bytes.length >>> 8));
                digest.update((byte) bytes.length);
                digest.update(bytes);
            }
            return "v1-" + HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    private synchronized void add(Key key, Severity severity, Sample sample) {
        Bucket bucket = buckets.get(key);
        if (bucket == null) {
            if (buckets.size() >= capacity) {
                dropped++;
                return;
            }
            bucket = new Bucket();
            buckets.put(key, bucket);
        }
        bucket.count++;
        bucket.first = Math.min(bucket.first, sample.timestamp());
        bucket.last = Math.max(bucket.last, sample.timestamp());
        if (severity == Severity.ERROR) {
            bucket.severity = severity;
        }
        if (bucket.samples.size() < sampleLimit) {
            bucket.samples.add(sample);
        }
    }

    public synchronized long dropped() {
        return dropped;
    }

    /** Transfer a bounded set of complete buckets to one sender. */
    public synchronized List<Issue> drain(int limit) {
        if (limit < 1) throw new IllegalArgumentException("Expected a positive batch size");
        List<Issue> result = new ArrayList<>();
        var iterator = buckets.entrySet().iterator();
        while (iterator.hasNext() && result.size() < limit) {
            var entry = iterator.next();
            result.add(entry.getValue().freeze(entry.getKey()));
            iterator.remove();
        }
        return List.copyOf(result);
    }

    public synchronized List<Issue> snapshot() {
        return buckets.entrySet().stream().map(e -> e.getValue().freeze(e.getKey())).toList();
    }

    private static final class Bucket {
        Severity severity = Severity.WARN;
        long count;
        long first = Long.MAX_VALUE;
        long last = Long.MIN_VALUE;
        final List<Sample> samples = new ArrayList<>();

        Issue freeze(Key key) {
            return new Issue(key, severity, count, first, last, List.copyOf(samples));
        }
    }
}
