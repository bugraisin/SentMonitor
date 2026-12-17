package io.github.bugraisin.sentmonitor.starter;

import io.github.bugraisin.sentmonitor.core.Telemetry.Mapping;
import org.springframework.core.env.Environment;
import java.util.*;

/** Read specific leaves of an explicitly selected indexed list. Never serialize the property source. */
final class SensorMappings {
    private static final String PREFIX = "sentmonitor.sensors.";
    private static final System.Logger LOG = System.getLogger(SensorMappings.class.getName());

    static List<Mapping> read(Environment env) {
        List<Mapping> rows = new ArrayList<>();
        try {
            String source = env.getProperty(PREFIX + "source", "").strip();
            if (source.isEmpty()) return List.of();
            checkPath(source);
            String idField = field(env, "id");
            String hostField = field(env, "ip");
            String portField = field(env, "port");
            String protocolField = field(env, "protocol");
            String topicField = field(env, "topic");
            String shared = env.getProperty(PREFIX + "shared-topic", "").strip();
            String fallback = env.getProperty(PREFIX + "default-protocol", "TCP");
            Set<String> ids = new HashSet<>();
            for (int i = 0; i < 128; i++) {
                String row = source + "[" + i + "].";
                String id = env.getProperty(row + idField);
                if (id == null) break;
                id = id.strip();
                String host = env.getProperty(row + hostField, "").strip();
                String port = env.getProperty(row + portField, "").strip();
                Integer number = port.isEmpty() ? null : Integer.valueOf(port);
                String protocol = env.getProperty(row + protocolField, fallback).strip().toUpperCase(Locale.ROOT);
                String topic = env.getProperty(row + topicField, "").strip();
                if (topic.isEmpty()) topic = shared;
                if (!id.matches("[A-Za-z0-9_.-]{1,128}") || !ids.add(id)
                        || !protocol.matches("TCP|UDP") || !topic.matches("[A-Za-z0-9_.-]{0,249}")
                        || topic.equals(".") || topic.equals("..")
                        || !(host.isEmpty() && number == null || host.matches("[A-Za-z0-9.-]{1,253}")
                             && number != null && number > 0 && number <= 65535)) {
                    throw new IllegalArgumentException();
                }
                rows.add(new Mapping(id, protocol, host, number, topic));
            }
            if (rows.isEmpty() || env.containsProperty(source+"["+rows.size()+"]."+idField))
                throw new IllegalArgumentException();
            return List.copyOf(rows);
        } catch (RuntimeException invalid) {
            LOG.log(System.Logger.Level.WARNING,
                    "SentMonitor ignored invalid sensor mappings. Check the indexed list, field names and values.");
            return List.of();
        }
    }

    private static String field(Environment env, String name) {
        String path = env.getProperty(PREFIX + name + "-field", name);
        checkPath(path);
        return path;
    }

    private static void checkPath(String path) {
        if (!path.matches("[A-Za-z0-9_-]+([.][A-Za-z0-9_-]+)*"))
            throw new IllegalArgumentException();
    }
}
