# Integrate SentMonitor into this Java service

You are the coding assistant inside the target repository. Inspect the repository, implement the smallest working integration, run the relevant tests and report the result. Keep this file as your instructions. No external SentMonitor documentation is required for the basic integration.

## 1. Inspect the application before editing

- Identify the executable Maven module, Java version, Spring Boot version, active logging backend, service name, local profile and existing tests. Start with one runnable adapter.
- Target Java 21 and Spring Boot 3.4.x with Log4j2 Core. An import of the Log4j API alone does not establish the backend. Check the runtime dependency tree for log4j-core, log4j-to-slf4j, Logback and the actual binding. Do not replace the logging backend without authorization. If incompatible, report the exact dependency and stop the incompatible change.
- Locate existing device lists, the canonical sensor ID, the executor that handles each message, communication callbacks and final producer acknowledgments. Work with the actual library interfaces. Never invent methods or assume a specific MEF API.
- Preserve message handling, retries, offsets, error propagation, timeouts and device commands. Do not connect to real devices, edit deployment manifests, publish messages externally, or include repository secrets or real endpoints in your report.

## 2. Enable basic monitoring first

Check that the application can resolve the following starter and its parent and transitive dependencies in the approved local or internal Maven repository. The version is a local build. If unavailable, report the missing coordinates. Building the SentMonitor source with its Maven wrapper using the install goal supplies the artifacts on that machine. Do not add an unapproved repository.

Add this once to the runnable module's dependencies. Follow existing dependency management conventions.

~~~xml
<dependency>
    <groupId>io.github.bugraisin</groupId>
    <artifactId>sentmonitor-spring-boot-starter</artifactId>
    <version>1.0.0-local</version>
</dependency>
~~~

Merge the following into the existing local profile. Do not duplicate a YAML root. Keep other profiles disabled unless explicitly requested.

~~~yaml
sentmonitor:
  enabled: true
~~~

The starter defaults to http://127.0.0.1:8787, spring.application.name, environment local and a generated instance ID. If the service has no unique Spring name, set sentmonitor.service-name. Use sentmonitor.server-url only for a separate, approved collector. Loopback inside a container refers to that container. This local collector has no authentication. Use synthetic data on a trusted machine.

Restart locally. Check for a new heartbeat in Services and samples in Runtime. Trigger one synthetic WARN or ERROR routed through the root logger. Verify an issue under this service. No dashboard profile, Kafka credentials or changes to business code are required for this basic path.

## 3. Reuse the existing YAML list when available

This step is optional. Do not create a second copy of the device inventory. Find a contiguous, zero-based indexed list in the active Spring Environment. Select its prefix and map the actual property names once. Never transmit the entire configuration, bootstrap secrets or credentials.

Example of an existing list. This example is not a request to create these devices.

~~~yaml
adapter:
  devices:
    - device-id: S-01
      network:
        address: 192.0.2.10
        port: 4001
      protocol: TCP
    - device-id: S-02
      network:
        address: 192.0.2.11
        port: 4002
      protocol: UDP
      topic: demo.sensor.02
~~~

Merge only this monitoring block, adjusted to the application's actual field paths.

~~~yaml
sentmonitor:
  enabled: true
  sensors:
    source: adapter.devices
    id-field: device-id
    ip-field: network.address
    port-field: network.port
    shared-topic: demo.shared
~~~

- Defaults are id, ip, port, protocol and topic. Override names with id-field, ip-field, port-field, protocol-field and topic-field. Nested fields use dotted paths. Omit overrides that match the defaults.
- One shared topic uses shared-topic. For a common topic already in application configuration, reference it with a Spring placeholder such as `${adapter.output-topic}` only if that property exists. An individual row's topic takes precedence. Leave Kafka information out when unknown.
- A missing protocol defaults to TCP. Set default-protocol to UDP for UDP-only lists. Provide both host and port or omit both. Each ID must be unique and use letters, digits, dots, underscores or hyphens. This version supports up to 128 sensors and one effective topic per row.
- If the structure is incompatible, keep basic monitoring enabled and report the limitation. Do not rewrite the application configuration to fit the SDK.
- Metadata is read on startup. It labels observations and does not open sockets, change adapter destinations or prove that messages arrived.

## 4. Add measurements only at well-defined boundaries

For more detailed coverage, inject the Spring bean of type `io.github.bugraisin.sentmonitor.core.Telemetry` using existing constructor injection. Cache the result of `telemetry.sensor(sensorId)` per sensor. Attach the independent calls below only where the application already observes each event.

~~~java
channel.connection(true);      // confirmed connection
channel.received(bytesRead);   // positive read, exactly once
channel.parseFailed();         // actual parser failure
channel.publishResult(ok);     // final producer callback, once
channel.connection(false);     // confirmed disconnect
~~~

Do not invent a connection state for a connectionless UDP source. A Kafka acknowledgment is not evidence that the consumer completed its work. Do not add blocking calls to the data path.

For logs, reuse the same stable ID in Log4j2 ThreadContext. Apply the scope on the thread executing the existing work. Capture the ID explicitly across asynchronous boundaries and restore prior context after each task.

~~~java
try (var scope = org.apache.logging.log4j.CloseableThreadContext.put("sensorId", sensorId)) {
    // Execute the existing operation or existing log statement here.
}
~~~

Never attach a guessed ID. Preserve service-level errors when the ID is unknown. Avoid full payloads and high-cardinality strings. Keep exceptions as the final logging argument. The optional sentmonitor.redact setting matches comma-separated literal values only. It does not sanitize original application logs or inventory labels.

## 5. Verify and hand back

1. Run the repository's existing build and relevant unit tests. Test the integration with a loopback collector or a stub. Do not rely on production infrastructure.
2. Check heartbeat, JVM metrics, a masked example error, two independent sensor IDs and one unlabelled log. Verify no sensor context leaks when reusing a worker thread.
3. If inventory mapping is enabled, verify a shared topic and an override. Verify that unrelated properties never appear in the pulse.
4. Check that application processing continues during a collector outage. Test disabling sentmonitor.enabled and verify no new SDK requests are made.
5. Report changed files, enabled profile, commands and results, observations actually verified, unresolved dependencies and any skipped checks. Include a rollback instruction. Do not claim devices are healthy based on an SDK heartbeat alone.
