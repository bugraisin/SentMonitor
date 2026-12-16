package io.github.bugraisin.sentmonitor.http;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.bugraisin.sentmonitor.core.IssueStore;
import java.io.IOException;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;

/** One in-flight batch per sender. Application threads only record into IssueStore. */
public final class BatchSender implements AutoCloseable {
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
    private final ObjectMapper mapper = new ObjectMapper();
    private final ExecutorService worker = Executors.newSingleThreadExecutor(Thread.ofVirtual().factory());
    private final AtomicLong lost = new AtomicLong();
    private final IssueStore store;
    private final URI endpoint;
    private CompletableFuture<Void> pending = CompletableFuture.completedFuture(null);

    public BatchSender(IssueStore store, URI endpoint) {
        this.store = Objects.requireNonNull(store);
        this.endpoint = Objects.requireNonNull(endpoint);
    }

    public long lostEvents() { return lost.get(); }

    public synchronized CompletableFuture<Void> sendNext() {
        if (pending.isDone()) pending = CompletableFuture.runAsync(this::publish, worker);
        return pending.copy();
    }

    private void publish() {
        var issues = store.drain(100);
        if (issues.isEmpty()) return;
        try {
            byte[] json = mapper.writeValueAsBytes(Map.of("id", UUID.randomUUID(), "issues", issues));
            var request = HttpRequest.newBuilder(endpoint).timeout(Duration.ofSeconds(3))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofByteArray(json)).build();
            for (int attempt = 0; ; attempt++) {
                int status = 0;
                try {
                    status = client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
                    if (status == 204) return;
                } catch (IOException e) {
                    if (attempt == 2) throw e;
                }
                if (attempt == 2 || (status > 0 && status < 500 && status != 429))
                    throw new IOException("Collector returned HTTP " + status);
                Thread.sleep(250L << attempt);
            }
        } catch (Exception e) {
            if (e instanceof InterruptedException) Thread.currentThread().interrupt();
            lost.addAndGet(issues.stream().mapToLong(IssueStore.Issue::occurrences).sum());
            throw new CompletionException(e);
        }
    }

    public void close() {
        worker.close();
        client.close();
    }
}
