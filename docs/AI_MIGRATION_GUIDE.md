# Logging migration instructions for a code assistant

Work inside the authorized application repository. Keep proprietary code, configuration, logs and binaries there. Use synthetic fixtures for every test.

1. Inventory the Java version, Spring Boot version, logging backend, shared readers, parser entry points, executors and Kafka callbacks. Report uncertainties. Preserve existing logging routes.
2. Follow [SDK integration](SDK_INTEGRATION.md). Keep collection disabled by default until local verification. Preserve business logic, reconnect behavior, offsets, retries, exception propagation and timings.
3. Identify the stable sensor ID at the boundary where the application already has it. Use one consistent ID across all modules. Never guess an ID from a stale thread, a message sequence or an address.
4. Scope context around work on the executing thread. Capture the sensor ID before dispatch and reinstall it in asynchronous callbacks. Verify that pooled threads restore prior context even on exceptions.
5. Keep messages stable and pass exceptions as the final argument. Log each failure once. Use WARN for degraded but recoverable outcomes and ERROR for failed operations. Preserve INFO and DEBUG for normal traffic. Avoid per-packet logging.
6. Exclude raw payloads, secrets, addresses, personal information and high-cardinality identifiers. Review exception messages separately. Never send credentials to a code assistant.
7. Add channel measurements only at observed boundaries. Do not create fake success events or change producer or consumer semantics.

Before

~~~java
log.error("Failed to parse sensor " + sensorId + " / " + error.getMessage());
~~~

After, in the existing failure handler

~~~java
try (var ignored = org.apache.logging.log4j.CloseableThreadContext.put("sensorId", sensorId)) {
    log.error("Failed to parse input", error);
}
~~~

If the ID is absent, leave it unset and record a service-level error. Do not alter the existing error handler's return or throw behavior.

## Acceptance checklist

- Verify two concurrent sensor IDs produce independent issues and an unlabelled event stays at service level.
- Verify repeated messages group correctly and a sample does not contain a known synthetic sensitive value.
- Verify the host continues processing when the collector is unreachable. Measure throughput and memory before and after instrumentation.
- Verify disabling the agent restores the original logging behavior.
- Report changed files, test evidence, skipped paths and remaining risks. Avoid unrelated refactoring.
