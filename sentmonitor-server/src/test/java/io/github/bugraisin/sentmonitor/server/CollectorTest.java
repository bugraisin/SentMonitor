package io.github.bugraisin.sentmonitor.server;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.bugraisin.sentmonitor.core.Telemetry;
import java.net.URI;
import java.net.http.*;
import java.nio.file.Path;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.web.servlet.context.ServletWebServerApplicationContext;
import static org.junit.jupiter.api.Assertions.*;

class CollectorTest {
    @Test void independentCollectorHandlesHeartbeatBatchRetryAndStatus(@TempDir Path temp) throws Exception {
        try (var ctx = (ServletWebServerApplicationContext) SpringApplication.run(Server.class,
                "--server.port=0", "--sentmonitor.mongo=",
                "--sentmonitor.file=" + temp.resolve("state.json"));
             var client = HttpClient.newHttpClient()) {
            URI api = URI.create("http://127.0.0.1:" + ctx.getWebServer().getPort() + "/api/");
            var json = new ObjectMapper();
            var initial = client.send(HttpRequest.newBuilder(api.resolve("dashboard")).build(), HttpResponse.BodyHandlers.ofString());
            var empty = json.readTree(initial.body());
            assertTrue(empty.required("entries").isEmpty());
            assertTrue(empty.required("services").isEmpty());
            assertFalse(empty.has("demo"));
            var removed = HttpRequest.newBuilder(api.resolve("simulation?action=burst"))
                    .header("Content-Type","application/json").POST(HttpRequest.BodyPublishers.ofString("{}")).build();
            assertEquals(404, client.send(removed, HttpResponse.BodyHandlers.discarding()).statusCode());
            var batch = new Ledger.Batch(UUID.randomUUID(), List.of(LedgerTest.event(1234, 500)));
            var pulse = new Telemetry.Pulse("track-adapter","demo","demo-unit", Telemetry.measure(0), List.of());
            for (String path : List.of("pulse","batches","batches","issues/1001?status=RESOLVED")) {
                Object value = path.equals("pulse") ? pulse : path.equals("batches") ? batch : Map.of();
                var request = HttpRequest.newBuilder(api.resolve(path)).header("Content-Type","application/json")
                        .POST(HttpRequest.BodyPublishers.ofByteArray(json.writeValueAsBytes(value))).build();
                var response = client.send(request, HttpResponse.BodyHandlers.discarding());
                assertTrue(response.statusCode() == 200 || response.statusCode() == 204);
            }
            var res = client.send(HttpRequest.newBuilder(api.resolve("dashboard")).build(), HttpResponse.BodyHandlers.ofString());
            var state = json.readTree(res.body());
            assertEquals(1, state.path("entries").size());
            assertEquals("demo-unit", state.at("/services/0/instance").asText());
            assertEquals(500, state.at("/entries/0/issue/occurrences").asLong());
            assertEquals("RESOLVED", state.at("/entries/0/status").asText());
        }
    }
}
