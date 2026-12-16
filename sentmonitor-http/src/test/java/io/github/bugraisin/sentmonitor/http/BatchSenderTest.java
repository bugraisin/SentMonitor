package io.github.bugraisin.sentmonitor.http;

import com.sun.net.httpserver.HttpServer;
import io.github.bugraisin.sentmonitor.core.IssueStore;
import java.net.*;
import java.util.List;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BatchSenderTest {
    @Test void transientFailureRetriesIdenticalBatch() throws Exception {
        var requests = new CopyOnWriteArrayList<String>();
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            requests.add(new String(exchange.getRequestBody().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8));
            exchange.sendResponseHeaders(requests.size() == 1 ? 503 : 204, -1);
            exchange.close();
        });
        server.start();
        var store = new IssueStore("dev", "test", 5, 3, List.of());
        store.record(123, IssueStore.Severity.WARN, null, "test", null);
        try (var sender = new BatchSender(store, URI.create("http://127.0.0.1:" + server.getAddress().getPort()))) {
            sender.sendNext().get(10, TimeUnit.SECONDS);
            assertEquals(2, requests.size());
            assertEquals(requests.getFirst(), requests.getLast());
            assertTrue(store.snapshot().isEmpty());
            assertEquals(0, sender.lostEvents());
        } finally {
            server.stop(0);
        }
    }
}
