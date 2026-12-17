# Spring Boot integration · 1.0.0-local

This local release targets Java 21, Spring Boot 3.4.0 and an existing Log4j2 Core backend. The example application is the reference integration. Use synthetic data and a trusted local machine. The API does not authenticate requests.

## Quick start

Add the starter dependency below and set `sentmonitor.enabled=true` in the local profile. The service uses spring.application.name and sends to the local collector by default. Open Services to check the first heartbeat. Dashboard profiles are optional.

## Install

Run `./mvnw install` from the source root on a connected build machine. In an offline build, mirror the parent POM, core, log4j2, http and spring-boot-starter artifacts and their transitive dependencies in the Maven repository used by the project. The dashboard ZIP alone does not populate Maven caches.

~~~xml
<dependency>
    <groupId>io.github.bugraisin</groupId>
    <artifactId>sentmonitor-spring-boot-starter</artifactId>
    <version>1.0.0-local</version>
</dependency>
~~~

Verify the active Log4j2 Core backend. A Log4j API import alone is insufficient. The starter leaves logging backend selection to the host application. Only events routed to the root logger after startup can reach the attached appender. Test custom logger additivity and configuration reloads in the target application.

~~~yaml
sentmonitor:
  enabled: true
  server-url: http://127.0.0.1:8787
  service-name: sample-adapter
  environment: local
  instance: local-01
  redact: private-demo-field
~~~

Use a unique instance per process. The default service name comes from `spring.application.name`, with a generated instance ID when omitted. Redaction is a comma-separated list of literal values. It applies to retained samples, not the application's original log files. Never put secrets in labels, sensor IDs, exception text or log parameters.

## Reuse existing configuration

For a list like `adapter.inputs[0].id`, select it once with `sentmonitor.sensors.source=adapter.inputs`. By default the starter reads id, ip, port, protocol and topic at startup. Set shared-topic within the sensors block for a default topic. The full [LLM guide](LLM_INTEGRATION.md) includes a nested-field example. This is optional. Measurements still require application callbacks.

## Observe sensor activity

Inject `io.github.bugraisin.sentmonitor.core.Telemetry` through the constructor and cache one channel per sensor. Report connection transitions only when known. Record bytes actually read, parser failures at the failure boundary, and the producer callback's final result. Prevent double counting across retry paths.

~~~java
var stream = telemetry.sensor(sensorId);
stream.connection(true);   // on successful connection
stream.received(bytesRead);
stream.parseFailed();      // on parse failure only
stream.publishResult(ok);  // completed producer operation
stream.connection(false);  // on disconnect
~~~

These calls are independent examples. Use no connection flag for connectionless input. A producer acknowledgment cannot certify consumer processing. Use the logging guide to associate individual errors with the same ID.

## Verify

Start the collector, then run the example JAR. Check Services for `stream-adapter`, Sensors for 15 synthetic channels, and Runtime for a second JVM. S-12 reports disconnected. S-09 alternates between data and silence. The example emits an error from S-07 and a warning from S-03. Stop the example and wait over 20 seconds. Alerts should report a missed heartbeat. Sensor connectivity then becomes unknown.

The SDK aggregates synchronously, sends up to 100 groups every five seconds on a worker, and retries transient failures twice. Each service accepts 256 pending groups and 128 sensor registrations. Retained samples are limited to three per group. Unsent in-memory groups are not guaranteed across shutdown. Use `sentmonitor.enabled=false` to disable the network agent and appender.
