package io.github.bugraisin.sentmonitor.core;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TelemetryTest {
    @Test void interleavedSensorsStaySeparate() {
        var sdk = new Telemetry();
        var a = sdk.sensor("A");
        a.connection(true);
        a.received(124);
        sdk.sensor("B").publishResult(false);
        a.publishResult(true);
        var flows = sdk.snapshot();
        assertEquals(124, flows.getFirst().bytes());
        assertEquals(1, flows.getLast().failures());
        assertEquals(0, flows.getFirst().failures());
        assertEquals(Telemetry.Link.UNKNOWN, flows.getLast().connection());
        assertEquals(0, flows.getLast().lastData());
    }

    @Test void cardinalityIsBounded() {
        var sdk = new Telemetry();
        for (int i = 0; i < 200; i++) sdk.sensor("A" + i);
        assertEquals(128, sdk.snapshot().size());
        assertEquals(72, sdk.ignoredRegistrations());
        assertTrue(Telemetry.measure(1).threads() > 0);
    }
}
