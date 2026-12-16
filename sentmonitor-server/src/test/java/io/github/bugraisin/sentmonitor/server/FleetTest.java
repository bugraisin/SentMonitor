package io.github.bugraisin.sentmonitor.server;

import io.github.bugraisin.sentmonitor.core.Telemetry;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class FleetTest {
    @Test void dataAndHeartbeatHaveSeparateClocks() {
        Fleet fleet = new Fleet();
        var telemetry = new Telemetry();
        var c = telemetry.sensor("A");
        c.connection(true);
        c.received(1);
        var p = new Telemetry.Pulse("test","qa","id",Telemetry.measure(0), telemetry.snapshot());
        long now = System.currentTimeMillis();
        fleet.update(p, now);
        assertFalse(fleet.snapshot(now).getFirst().alerts().contains("A data stale"));
        assertTrue(fleet.snapshot(now+21000).getFirst().alerts().contains("Heartbeat overdue"));
        fleet.update(p, now+21000);
        assertTrue(fleet.snapshot(now+21000).getFirst().alerts().contains("A data stale"));
        assertTrue(fleet.snapshot(now+86460000).isEmpty());
    }
    @Test void historyIsBoundedAndSeparateByInstance() {
        Fleet fleet = new Fleet();
        var m = Telemetry.measure(0);
        for (int i=0; i<140; i++) fleet.update(new Telemetry.Pulse("test","qa","id",m,List.of()),i);
        fleet.update(new Telemetry.Pulse("test","qa","id2",m,List.of()),141);
        assertEquals(120,fleet.snapshot(142).getFirst().metrics().size());
        assertEquals(1,fleet.snapshot(142).getLast().metrics().size());
    }
}
