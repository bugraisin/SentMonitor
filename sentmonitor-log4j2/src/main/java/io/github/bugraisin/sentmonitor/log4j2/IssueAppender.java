package io.github.bugraisin.sentmonitor.log4j2;

import io.github.bugraisin.sentmonitor.core.IssueStore;
import java.util.Objects;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Property;

public final class IssueAppender extends AbstractAppender {
    private final IssueStore store;

    public IssueAppender(IssueStore store) {
        super("SentMonitor", null, null, true, Property.EMPTY_ARRAY);
        this.store = Objects.requireNonNull(store);
    }

    @Override
    public void append(LogEvent event) {
        Level level = event.getLevel();
        if (!level.isMoreSpecificThan(Level.WARN) || level == Level.OFF
                || event.getLoggerName().startsWith("io.github.bugraisin.sentmonitor.")) {
            return;
        }
        Object id = event.getContextData().getValue("sensorId");
        store.record(event.getTimeMillis(),
                level.isMoreSpecificThan(Level.ERROR) ? IssueStore.Severity.ERROR : IssueStore.Severity.WARN,
                id instanceof String sensor ? sensor : null,
                event.getMessage().getFormattedMessage(), event.getThrown());
    }
}
