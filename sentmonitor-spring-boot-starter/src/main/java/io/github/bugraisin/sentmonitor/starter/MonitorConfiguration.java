package io.github.bugraisin.sentmonitor.starter;

import io.github.bugraisin.sentmonitor.core.Telemetry;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.*;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;

@AutoConfiguration
@ConditionalOnClass(name = "org.apache.logging.log4j.core.LoggerContext")
public class MonitorConfiguration {
    @Bean
    @ConditionalOnMissingBean
    Telemetry sentMonitorTelemetry() { return new Telemetry(); }

    @Bean(destroyMethod = "close")
    @ConditionalOnProperty(name = "sentmonitor.enabled", havingValue = "true")
    Agent sentMonitorAgent(Environment environment, Telemetry telemetry) {
        return new Agent(environment, telemetry);
    }
}
