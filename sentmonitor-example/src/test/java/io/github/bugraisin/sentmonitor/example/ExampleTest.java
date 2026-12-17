package io.github.bugraisin.sentmonitor.example;

import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.util.concurrent.*;
import java.nio.charset.StandardCharsets;
import org.springframework.boot.SpringApplication;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ExampleTest {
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
        try (var context = SpringApplication.run(Example.class,
                "--sentmonitor.server-url=http://127.0.0.1:" + server.getAddress().getPort())) {
            String collected = batches.poll(16, TimeUnit.SECONDS);
            assertNotNull(collected);
            assertTrue(collected.contains("stream-adapter"));
            assertTrue(collected.contains("S-07"));
            assertFalse(collected.contains("private-demo-field"));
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
