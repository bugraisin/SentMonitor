package io.github.bugraisin.sentmonitor.starter;

import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.util.concurrent.*;
import java.nio.charset.StandardCharsets;
import org.springframework.boot.SpringApplication;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class StarterIntegrationTest {
    @org.springframework.boot.autoconfigure.SpringBootApplication
    static class TestApp {}
    @Test void autoConfigurationConnectsRealLog4jEventsAndMetrics() throws Exception {
        var pulses = new LinkedBlockingQueue<String>();
        var batches = new LinkedBlockingQueue<String>();
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/", exchange -> {
            String path = exchange.getRequestURI().getPath();
            var queue = path.endsWith("/pulse") ? pulses : batches;
            queue.add(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            exchange.sendResponseHeaders(204, -1);
            exchange.close();
        });
        server.start();
        try (var context = SpringApplication.run(TestApp.class,
                "--sentmonitor.enabled=true", "--spring.application.name=stream-adapter",
                "--sentmonitor.redact=private-test-field", "--sentmonitor.sensors.source=adapter.inputs",
                "--sentmonitor.sensors.shared-topic=demo.shared", "--adapter.inputs[0].id=S-01",
                "--adapter.inputs[1].id=S-02", "--adapter.inputs[1].ip=192.0.2.11",
                "--adapter.inputs[1].port=4002", "--adapter.inputs[1].topic=demo.sensor.02",
                "--sentmonitor.server-url=http://127.0.0.1:" + server.getAddress().getPort())) {
            context.getBean(io.github.bugraisin.sentmonitor.core.Telemetry.class).sensor("S-07").connection(false);
            try (var scope = org.apache.logging.log4j.CloseableThreadContext.put("sensorId","S-07")) {
                org.apache.logging.log4j.LogManager.getLogger("test.input").error("Invalid field private-test-field");
            }
            String collected = batches.poll(16, TimeUnit.SECONDS);
            assertNotNull(collected);
            assertTrue(collected.contains("stream-adapter"));
            assertTrue(collected.contains("S-07"));
            assertFalse(collected.contains("private-test-field"));
            assertTrue(collected.contains("[redacted]"));
            String first = pulses.poll(5,TimeUnit.SECONDS);
            assertNotNull(first);
            assertTrue(first.contains("demo.shared"));
            assertTrue(first.contains("demo.sensor.02"));
            assertTrue(first.contains("192.0.2.11"));
            String next = pulses.poll(8,TimeUnit.SECONDS);
            assertNotNull(next);
            assertTrue(next.contains("DISCONNECTED"));
            assertTrue(next.contains("parseErrors"));
        } finally { server.stop(0); }
    }
}
