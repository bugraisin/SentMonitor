package io.github.bugraisin.sentmonitor.server;

import com.mongodb.client.*;
import jakarta.annotation.PreDestroy;
import java.io.IOException;
import io.github.bugraisin.sentmonitor.core.Telemetry;
import java.nio.file.Path;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.*;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.http.*;
import org.springframework.scheduling.annotation.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@SpringBootApplication(exclude = org.springframework.boot.autoconfigure.mongo.MongoAutoConfiguration.class)
@EnableScheduling
@RestController
@RequestMapping("/api")
public class Server {
    public static void main(String[] args) { SpringApplication.run(Server.class, args); }

    private final Ledger ledger;
    private final MongoClient client;
    private final List<Telemetry.Reading> metrics = new ArrayList<>();
    private final Fleet fleet = new Fleet();
    private final Integrations integrations;
    @Value("${sentmonitor.kafka-brokers:127.0.0.1:29092}")
    private String brokers;

    public Server(@Value("${sentmonitor.mongo:}") String mongo,
                  @Value("${sentmonitor.file}") String file) throws IOException {
        client = mongo.isBlank() ? null : MongoClients.create(mongo);
        integrations = new Integrations(Path.of(file + ".profiles.json"), client==null ? null :
                client.getDatabase("sentmonitor").getCollection("profiles"));
        ledger = client == null ? new Ledger(Path.of(file))
                : new Ledger(client.getDatabase("sentmonitor").getCollection("issues"));
        measure();
    }

    @PreDestroy
    void close() { if (client != null) client.close(); }

    @PostMapping("/pulse")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void pulse(@RequestBody Telemetry.Pulse pulse) {
        try { fleet.update(pulse, System.currentTimeMillis()); }
        catch (IllegalArgumentException e) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST); }
        catch (IllegalStateException e) { throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS); }
    }

    @Scheduled(fixedDelay = 5000, initialDelay = 5000)
    synchronized void measure() {
        metrics.add(Telemetry.measure(0));
        if (metrics.size() > 120) metrics.removeFirst();
    }

    @GetMapping("/dashboard")
    synchronized Map<String, Object> dashboard() {
        return Map.of("entries", ledger.entries(), "metrics", List.copyOf(metrics),
                "storage", client == null ? "Local file" : "MongoDB",
                "services", fleet.snapshot(System.currentTimeMillis(),integrations.current().profiles()),
                "profiles",integrations.current(), "allowedBrokers",brokers,
                "now", System.currentTimeMillis());
    }

    @PutMapping(value="/profiles", consumes=MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<?> save(@RequestBody Integrations.Config request) throws IOException {
        try { return ResponseEntity.ok(integrations.save(request)); }
        catch (ConcurrentModificationException e) {
            return ResponseEntity.status(409).body("Settings changed in another window. Reload before editing.");
        } catch (IllegalArgumentException e) { return ResponseEntity.badRequest().body(e.getMessage()); }
    }

    @PostMapping(value="/kafka/report", consumes=MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<?> report(@RequestBody Integrations.Profile profile) {
        try { return ResponseEntity.ok(KafkaReport.read(profile,brokers)); }
        catch (IllegalArgumentException e) { return ResponseEntity.badRequest().body(e.getMessage()); }
        catch (Exception e) {
            if (e instanceof InterruptedException) Thread.currentThread().interrupt();
            return ResponseEntity.status(502).body("Unable to read Kafka metadata. Check broker access, topic names and group permissions.");
        }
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
}
