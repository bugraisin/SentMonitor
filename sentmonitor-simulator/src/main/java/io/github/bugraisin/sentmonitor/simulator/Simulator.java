package io.github.bugraisin.sentmonitor.simulator;

import io.github.bugraisin.sentmonitor.core.IssueStore;
import io.github.bugraisin.sentmonitor.log4j2.IssueAppender;
import java.util.List;
import java.util.Locale;
import io.github.bugraisin.sentmonitor.http.BatchSender;
import java.net.URI;
import org.apache.logging.log4j.CloseableThreadContext;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.core.LoggerContext;
import org.apache.logging.log4j.core.config.DefaultConfiguration;

public final class Simulator {
    static IssueStore run() {
        IssueStore store = new IssueStore("demo", "sample-adapter", 100, 3, List.of("synthetic-value"));
        try (var context = new LoggerContext("demo")) {
            var config = new DefaultConfiguration();
            var root = config.getRootLogger();
            List.copyOf(root.getAppenders().keySet()).forEach(root::removeAppender);
            root.setLevel(Level.INFO);
            var appender = new IssueAppender(store);
            appender.start();
            config.addAppender(appender);
            root.addAppender(appender, null, null);
            context.start(config);
            var log = context.getLogger("sample.adapter");
            for (int i = 1; i <= 15; i++) {
                try (var scope = CloseableThreadContext.put("sensorId", String.format(Locale.ROOT, "S-%02d", i))) {
                    log.info("Connected");
                    if (i == 7) {
                        for (int n = 1; n <= 10_000; n++) {
                            log.error("Cannot parse message id {}", n,
                                    new IllegalArgumentException("Invalid field synthetic-value"));
                        }
                    }
                }
            }
            log.warn("Input queue high");
        }
        return store;
    }

    public static void main(String[] args) {
        IssueStore store = run();
        System.out.println("15 synthetic sensors | sample-adapter");
        for (var issue : store.snapshot()) {
            String sensor = issue.key().sensorId();
            System.out.printf("%-7s %-10s %5d events | %d samples | %s%n",
                    issue.severity(), sensor == null ? "service" : sensor, issue.occurrences(),
                    issue.samples().size(), issue.samples().getFirst().message());
        }
        System.out.println("Dropped events: " + store.dropped());
        if (List.of(args).contains("--publish")) {
            try (var sender = new BatchSender(store, URI.create("http://127.0.0.1:8787/api/batches"))) {
                sender.sendNext().join();
                System.out.println("Published to local SentMonitor");
            }
        }
    }
}
