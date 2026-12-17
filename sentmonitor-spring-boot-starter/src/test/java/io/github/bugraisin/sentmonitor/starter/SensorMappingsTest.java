package io.github.bugraisin.sentmonitor.starter;

import org.junit.jupiter.api.Test;
import org.springframework.core.env.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class SensorMappingsTest {
    private StandardEnvironment env(Map<String,Object> map) {
        var env = new StandardEnvironment();
        env.getPropertySources().addFirst(new MapPropertySource("test",map));
        return env;
    }

    @Test void optInOnly() {
        assertTrue(SensorMappings.read(env(Map.of("devices[0].id","ABC"))).isEmpty());
    }

    @Test void oneMappingHandlesFifteenSensorsWithoutCopyingOtherFields() {
        var settings = new HashMap<String,Object>();
        settings.put("sentmonitor.sensors.source","adapter.devices");
        settings.put("sentmonitor.sensors.id-field","device-id");
        settings.put("sentmonitor.sensors.ip-field","network.address");
        settings.put("sentmonitor.sensors.shared-topic","common");
        for (int i=0; i<15; i++) {
            String key="adapter.devices["+i+"].";
            settings.put(key+"device-id","S-"+i);
            settings.put(key+"network.address","192.0.2."+(i+1));
            settings.put(key+"port",4000+i);
            settings.put(key+"password","do-not-send");
        }
        settings.put("adapter.devices[4].topic","individual");
        var rows=SensorMappings.read(env(settings));
        assertEquals(15,rows.size());
        assertEquals("common",rows.getFirst().topic());
        assertEquals("individual",rows.get(4).topic());
        assertFalse(rows.toString().contains("do-not-send"));
        assertEquals(4014,rows.getLast().port());
    }

    @Test void invalidOptionalMappingDoesNotBreakStartup() {
        assertTrue(SensorMappings.read(env(Map.of("sentmonitor.sensors.source","devices",
                "devices[0].id","A","devices[0].ip","192.0.2.1","devices[0].port",70000))).isEmpty());
    }
}
