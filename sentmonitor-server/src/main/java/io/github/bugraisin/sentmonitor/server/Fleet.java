package io.github.bugraisin.sentmonitor.server;

import io.github.bugraisin.sentmonitor.core.Telemetry.*;
import java.util.*;

final class Fleet {
    static final long TIMEOUT = 20000;
    private record Id(String environment, String service, String instance) {}
    record Service(String environment, String service, String instance, long seen,
                   List<Reading> metrics, List<Flow> flows, List<String> alerts, int heartbeatSeconds, int dataSeconds,
                   List<Mapping> mappings) {}
    private final Map<Id,Service> services = new LinkedHashMap<>();

    private static boolean valid(String s) { return s != null && !s.isBlank() && s.length() <= 128; }

    synchronized void update(Pulse pulse, long now) {
        if (!valid(pulse.service()) || !valid(pulse.environment()) || !valid(pulse.instance())
                || pulse.metric() == null || !Double.isFinite(pulse.metric().cpu())
                || pulse.flows() == null || pulse.flows().size() > 128
                || pulse.flows().stream().anyMatch(f -> f == null || !valid(f.sensorId()) || f.connection() == null))
            throw new IllegalArgumentException();
        Id id = new Id(pulse.environment(), pulse.service(), pulse.instance());
        if (pulse.mappings().size()>128) throw new IllegalArgumentException();
        if (!pulse.mappings().isEmpty()) Integrations.validate(new Integrations.Profile("sdk","sdk",20,20,"","","",
                pulse.mappings().stream().map(m->new Integrations.Route(m.sensor(),m.protocol(),m.host(),m.port(),m.topic())).toList()));
        services.values().removeIf(s -> now - s.seen() > 86400000);
        Service prev = services.get(id);
        if (prev == null && services.size() >= 64) throw new IllegalStateException();
        List<Reading> history = prev == null ? new ArrayList<>() : new ArrayList<>(prev.metrics());
        history.add(pulse.metric());
        if (history.size() > 120) history.removeFirst();
        services.put(id, new Service(id.environment(), id.service(), id.instance(), now,
                List.copyOf(history), List.copyOf(pulse.flows()), List.of(),20,20,pulse.mappings()));
    }

    synchronized List<Service> snapshot(long now) {
        return snapshot(now,List.of());
    }

    synchronized List<Service> snapshot(long now, List<Integrations.Profile> profiles) {
        return services.values().stream().filter(s -> now - s.seen() <= 86400000).map(s -> {
            var profile = profiles.stream().filter(p -> p.matches(s.environment(),s.service())).findFirst();
            int heartbeat = profile.map(Integrations.Profile::heartbeatSeconds).orElse(20);
            int data = profile.map(Integrations.Profile::dataSeconds).orElse(20);
            List<String> alerts = new ArrayList<>();
            Reading m = s.metrics().getLast();
            if (now - s.seen() > heartbeat*1000L) alerts.add("Heartbeat overdue");
            else {
                if (m.deadlocked() > 0) alerts.add("Deadlocked threads");
                if (m.maxHeap() > 0 && m.heap() > m.maxHeap() * .85) alerts.add("Heap above 85%");
                if (m.lost() > 0) alerts.add("Telemetry delivery loss");
                for (Flow flow : s.flows()) {
                    if (flow.connection() == Link.DISCONNECTED) alerts.add(flow.sensorId() + " disconnected");
                    else if (flow.lastData() > 0 && now - flow.lastData() > data*1000L)
                        alerts.add(flow.sensorId() + " data stale");
                }
            }
            return new Service(s.environment(), s.service(), s.instance(), s.seen(), s.metrics(), s.flows(), alerts,heartbeat,data,s.mappings());
        }).toList();
    }
}
