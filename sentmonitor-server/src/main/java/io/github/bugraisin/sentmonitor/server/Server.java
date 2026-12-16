package io.github.bugraisin.sentmonitor.server;

import com.mongodb.client.*;
import jakarta.annotation.PreDestroy;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.file.Path;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.*;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.http.*;
import org.springframework.scheduling.annotation.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@SpringBootApplication
@EnableScheduling
@RestController
@RequestMapping("/api")
public class Server {
    public static void main(String[] args) { SpringApplication.run(Server.class, args); }

    private final Ledger ledger;
    private final MongoClient client;
    private final boolean demo;
    private volatile boolean running;
    private final List<Measurement> metrics = new ArrayList<>();

    public Server(@Value("${sentmonitor.mongo:}") String mongo,
                  @Value("${sentmonitor.file}") String file,
                  @Value("${sentmonitor.demo}") boolean demo) throws IOException {
        this.demo = running = demo;
        client = mongo.isBlank() ? null : MongoClients.create(mongo);
        ledger = client == null ? new Ledger(Path.of(file))
                : new Ledger(client.getDatabase("sentmonitor").getCollection(demo ? "demo" : "issues"));
        if (demo && ledger.entries().isEmpty()) Demo.seed(ledger);
        measure();
    }

    @PreDestroy
    void close() { if (client != null) client.close(); }

    record Measurement(long at, double cpu, long heap, long maxHeap, int threads, int blocked, long gc) {}

    @Scheduled(fixedDelay = 5000, initialDelay = 5000)
    synchronized void measure() {
        var heap = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage();
        var os = (com.sun.management.OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean();
        var threads = ManagementFactory.getThreadMXBean();
        int blocked = (int) Arrays.stream(threads.getThreadInfo(threads.getAllThreadIds()))
                .filter(Objects::nonNull).filter(t -> t.getThreadState() == Thread.State.BLOCKED).count();
        long gc = ManagementFactory.getGarbageCollectorMXBeans().stream()
                .mapToLong(b -> Math.max(0, b.getCollectionCount())).sum();
        metrics.add(new Measurement(System.currentTimeMillis(), os.getProcessCpuLoad(), heap.getUsed(),
                heap.getMax(), threads.getThreadCount(), blocked, gc));
        if (metrics.size() > 120) metrics.removeFirst();
    }

    @Scheduled(fixedDelay = 15000, initialDelay = 15000)
    void simulate() throws IOException {
        if (running) Demo.tick(ledger);
    }

    @GetMapping("/dashboard")
    synchronized Map<String, Object> dashboard() {
        return Map.of("entries", ledger.entries(), "metrics", List.copyOf(metrics),
                "demo", demo, "running", running, "storage", client == null ? "Local file" : "MongoDB",
                "now", System.currentTimeMillis());
    }

    @PostMapping("/batches")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void collect(@RequestBody Ledger.Batch batch) throws IOException {
        try { ledger.ingest(batch); }
        catch (IllegalArgumentException e) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST); }
        catch (IllegalStateException e) { throw new ResponseStatusException(HttpStatus.INSUFFICIENT_STORAGE); }
    }

    @PostMapping(value = "/issues/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    void change(@PathVariable("id") int id, @RequestParam("status") Ledger.Status status) throws IOException {
        if (!ledger.change(id, status)) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }

    @PostMapping(value = "/simulation", consumes = MediaType.APPLICATION_JSON_VALUE)
    void simulation(@RequestParam("action") String action) throws IOException {
        if (!demo) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        switch (action) {
            case "pause" -> running = false;
            case "resume" -> running = true;
            case "burst" -> Demo.burst(ledger);
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
    }
}
