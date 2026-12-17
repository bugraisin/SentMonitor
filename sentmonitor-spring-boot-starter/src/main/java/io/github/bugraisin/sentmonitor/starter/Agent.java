package io.github.bugraisin.sentmonitor.starter;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.bugraisin.sentmonitor.core.*;
import io.github.bugraisin.sentmonitor.http.BatchSender;
import io.github.bugraisin.sentmonitor.log4j2.IssueAppender;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.Logger;
import org.apache.logging.log4j.core.LoggerContext;
import org.springframework.core.env.Environment;
import java.io.IOException;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;

final class Agent implements AutoCloseable {
    private final ScheduledExecutorService timer = Executors.newSingleThreadScheduledExecutor(
            Thread.ofPlatform().daemon().name("sentmonitor-pulse").factory());
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
    private final ObjectMapper mapper = new ObjectMapper();
    private final String service, environment, instance;
    private final URI endpoint;
    private final Telemetry telemetry;
    private final List<Telemetry.Mapping> mappings;
    private final IssueStore store;
    private final BatchSender sender;
    private final IssueAppender appender;
    private final Logger root;

    Agent(Environment config, Telemetry telemetry) {
        this.telemetry = telemetry;
        mappings = SensorMappings.read(config);
        mappings.forEach(m -> telemetry.sensor(m.sensor()));
        service = config.getProperty("sentmonitor.service-name", config.getProperty("spring.application.name", "application"));
        environment = config.getProperty("sentmonitor.environment", "local");
        instance = config.getProperty("sentmonitor.instance", UUID.randomUUID().toString());
        var url = URI.create(config.getProperty("sentmonitor.server-url", "http://127.0.0.1:8787"));
        endpoint = url.resolve("/api/pulse");
        List<String> literals = Arrays.stream(config.getProperty("sentmonitor.redact", "").split(","))
                .map(String::strip).filter(s -> !s.isBlank()).toList();
        store = new IssueStore(environment, service, 256, 3, literals);
        sender = new BatchSender(store, url.resolve("/api/batches"));
        appender = new IssueAppender(store);
        var context = LogManager.getContext(false);
        root = context instanceof LoggerContext ctx ? ctx.getRootLogger() : null;
        if (root != null) {
            appender.start();
            root.addAppender(appender);
        }
        timer.scheduleWithFixedDelay(this::tick, 0, 5, TimeUnit.SECONDS);
    }

    private void tick() {
        try {
            sender.sendNext();
            var pulse = new Telemetry.Pulse(service, environment, instance,
                    Telemetry.measure(store.dropped() + sender.lostEvents()), telemetry.snapshot(), mappings);
            var request = HttpRequest.newBuilder(endpoint).timeout(Duration.ofSeconds(2))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofByteArray(mapper.writeValueAsBytes(pulse))).build();
            client.send(request, HttpResponse.BodyHandlers.discarding());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (IOException | RuntimeException ignored) {
            // Skip a failed measurement. The next tick is independent of the collector.
        }
    }

    @Override public void close() {
        if (root != null) root.removeAppender(appender);
        appender.stop();
        timer.shutdownNow();
        timer.close();
        sender.close();
        client.close();
    }
}
