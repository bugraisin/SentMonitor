package io.github.bugraisin.sentmonitor.core;

import java.lang.management.ManagementFactory;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** Cumulative per-sensor counters. No payloads, addresses or topic content are retained. */
public final class Telemetry {
    public enum Link { UNKNOWN, CONNECTED, DISCONNECTED }
    public record Flow(String sensorId, Link connection, long lastData, long bytes, long messages,
                       long published, long failures, long parseErrors) {}
    public record Reading(long at, double cpu, long heap, long maxHeap, int threads, int blocked,
                          long gc, int deadlocked, long lost) {}
    public record Mapping(String sensor, String protocol, String host, Integer port, String topic) {}
    public record Pulse(String service, String environment, String instance, Reading metric,
                        List<Flow> flows, List<Mapping> mappings) {
        public Pulse(String service, String environment, String instance, Reading metric, List<Flow> flows) {
            this(service,environment,instance,metric,flows,List.of());
        }
        public Pulse {
            mappings = mappings == null ? List.of() : List.copyOf(mappings);
        }
    }
    public static final class Channel {
        private volatile Link link = Link.UNKNOWN;
        private volatile long last;
        private final LongAdder bytes = new LongAdder(), messages = new LongAdder(),
                published = new LongAdder(), failures = new LongAdder(), parseErrors = new LongAdder();
        public void connection(boolean connected) { link = connected ? Link.CONNECTED : Link.DISCONNECTED; }
        public void received(int size) {
            if (size < 0) return;
            bytes.add(size);
            messages.increment();
            last = System.currentTimeMillis();
        }
        public void publishResult(boolean success) { (success ? published : failures).increment(); }
        public void parseFailed() { parseErrors.increment(); }
        private Flow flow(String name) {
            return new Flow(name, link, last, bytes.sum(), messages.sum(), published.sum(),
                    failures.sum(), parseErrors.sum());
        }
    }

    private final Map<String, Channel> channels = new LinkedHashMap<>();
    private final Channel overflow = new Channel();
    private final LongAdder ignored = new LongAdder();

    /** Cache this handle once per sensor, outside the message loop. */
    public synchronized Channel sensor(String id) {
        if (id == null || id.isBlank() || id.length() > 128 || (!channels.containsKey(id) && channels.size() >= 128)) {
            ignored.increment();
            return overflow;
        }
        return channels.computeIfAbsent(id, key -> new Channel());
    }

    public synchronized List<Flow> snapshot() {
        return channels.entrySet().stream().map(e -> e.getValue().flow(e.getKey())).toList();
    }

    public long ignoredRegistrations() { return ignored.sum(); }

    public static Reading measure(long lost) {
        var heap = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage();
        var base = ManagementFactory.getOperatingSystemMXBean();
        double cpu = base instanceof com.sun.management.OperatingSystemMXBean os ? os.getProcessCpuLoad() : -1;
        var threads = ManagementFactory.getThreadMXBean();
        int blocked = (int) Arrays.stream(threads.getThreadInfo(threads.getAllThreadIds()))
                .filter(Objects::nonNull).filter(t -> t.getThreadState() == Thread.State.BLOCKED).count();
        long[] locks = threads.isSynchronizerUsageSupported() ? threads.findDeadlockedThreads()
                : threads.findMonitorDeadlockedThreads();
        long gc = ManagementFactory.getGarbageCollectorMXBeans().stream()
                .mapToLong(b -> Math.max(0, b.getCollectionCount())).sum();
        return new Reading(System.currentTimeMillis(), cpu, heap.getUsed(), heap.getMax(),
                threads.getThreadCount(), blocked, gc, locks == null ? 0 : locks.length, lost);
    }
}
