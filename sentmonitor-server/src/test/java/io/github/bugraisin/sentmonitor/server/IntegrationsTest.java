package io.github.bugraisin.sentmonitor.server;

import static org.junit.jupiter.api.Assertions.*;
import io.github.bugraisin.sentmonitor.core.Telemetry;
import java.nio.file.Path;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.io.TempDir;
import io.github.bugraisin.sentmonitor.server.Integrations.*;

class IntegrationsTest {
    @TempDir Path dir;
    private Profile example(String topic) {
        return new Profile("demo","adapter",60,5,"127.0.0.1:29092","demo-reader","demo.shared",
            List.of(new Route("S-01","TCP","192.0.2.10",4001,""),
                    new Route("S-02","UDP","",null,topic)));
    }

    @Test void sharedAndIndividualTopics() {
        assertEquals(Set.of("demo.shared"),example("").topics());
        assertEquals(Set.of("demo.shared","demo.sensor.02"),example("demo.sensor.02").topics());
    }

    @Test void atomicConfigurationAndConflicts() throws Exception {
        Path file=dir.resolve("profiles.json");
        var store=new Integrations(file,null);
        store.save(new Config(0,List.of(example(""))));
        assertThrows(ConcurrentModificationException.class,()->store.save(new Config(0,List.of())));
        assertThrows(IllegalArgumentException.class,()->store.save(new Config(1,List.of(example("bad topic")))));
        assertThrows(IllegalArgumentException.class,()->store.save(new Config(1,List.of(example(""),example("")))));
        assertEquals(store.current(),new Integrations(file,null).current());
    }

    @Test void profileTimeoutOnlyAffectsItsService() {
        Fleet fleet = new Fleet();
        var telemetry = new Telemetry();
        telemetry.sensor("S-01").received(10);
        for (String env : List.of("demo","other"))
            fleet.update(new Telemetry.Pulse("adapter",env,"1",Telemetry.measure(0),telemetry.snapshot()), System.currentTimeMillis());
        var list=fleet.snapshot(System.currentTimeMillis()+25000,List.of(example("")));
        assertTrue(list.getFirst().alerts().contains("S-01 data stale"));
        assertTrue(list.getLast().alerts().contains("Heartbeat overdue"));
    }

    @Test void otherBrokersRemainInventoryOnly() {
        assertThrows(IllegalArgumentException.class,()->KafkaReport.read(example(""),""));
    }

    @Test @EnabledIfSystemProperty(named="lab",matches="true")
    void readsLocalKafka() throws Exception {
        var rows=KafkaReport.read(example("demo.sensor.02"),"127.0.0.1:29092");
        assertEquals(2,rows.size());
        assertEquals(20,rows.getFirst().endOffset());
        assertEquals(15L,rows.getFirst().lag());
        assertNull(rows.getLast().lag());
    }
}
