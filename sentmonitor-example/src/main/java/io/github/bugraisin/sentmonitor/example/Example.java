package io.github.bugraisin.sentmonitor.example;

import io.github.bugraisin.sentmonitor.core.Telemetry;
import org.apache.logging.log4j.*;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.*;

@SpringBootApplication
@EnableScheduling
public class Example {
    private static final Logger log = LogManager.getLogger("demo.adapter");
    private final Telemetry telemetry;
    private long tick;

    public Example(Telemetry telemetry) { this.telemetry = telemetry; }

    public static void main(String[] args) { SpringApplication.run(Example.class, args); }

    @Scheduled(fixedRate = 1000)
    public void receive() {
        for (int i = 1; i <= 15; i++) {
            String id = i < 10 ? "S-0" + i : "S-" + i;
            var flow = telemetry.sensor(id);
            flow.connection(i != 12);
            if (i == 12 || (i == 9 && tick % 60 > 20)) continue;
            flow.received(256 + i);
            try (var scope = CloseableThreadContext.put("sensorId", id)) {
                if (i == 7 && tick % 30 == 0) {
                    flow.parseFailed();
                    log.error("Unexpected frame length", new IllegalArgumentException("private-demo-field"));
                } else {
                    boolean success = i != 3 || tick % 40 != 0;
                    flow.publishResult(success);
                    if (!success) log.warn("Publish retry limit reached");
                }
            }
        }
        tick++;
    }
}
