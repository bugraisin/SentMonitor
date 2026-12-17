package io.github.bugraisin.sentmonitor.log4j2;

import io.github.bugraisin.sentmonitor.core.IssueStore;

import java.util.List;
import java.util.Locale;


import org.apache.logging.log4j.CloseableThreadContext;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.core.LoggerContext;
import org.apache.logging.log4j.core.config.DefaultConfiguration;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class IssueAppenderTest {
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

    @Test
    void realLogEventsAreFilteredGroupedAndRedacted() {
        var store = run();
        var issues = store.snapshot();
        assertEquals(0, store.dropped());
        assertEquals(2, issues.size());
        var error = issues.getFirst();
        assertEquals("S-07", error.key().sensorId());
        assertEquals(10_000, error.occurrences());
        assertEquals(3, error.samples().size());
        assertTrue(error.samples().getFirst().exception().contains("[redacted]"));
        assertFalse(issues.toString().contains("synthetic-value"));
        assertNull(issues.getLast().key().sensorId());
        assertEquals(1, issues.getLast().occurrences());
    }
}
