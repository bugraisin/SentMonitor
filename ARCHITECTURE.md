# SentMonitor local architecture

The local release polls the dashboard every five seconds and keeps live service measurements in memory. A single local collector commits issues to a MongoDB snapshot or a JSON file. The diagram describes the target architecture. Server-sent events, shared deployment and external identity management remain future work.

~~~mermaid
flowchart LR
    A[Java application or simulator] --> B[In-process SDK]
    B -->|HTTP batches| C[Spring Boot collector]
    C --> D[(MongoDB)]
    C -->|REST and server-sent events| E[Web dashboard]
~~~

## SDK

Target Java 21, Maven and Spring Boot 3.4.0 compatibility. Keep aggregation independent of Spring. Verify the active logging backend before attaching a Log4j2 Core appender. The Log4j API import alone does not establish which backend handles events.

Capture eligible WARN and ERROR events with their original context. Prefer an explicit sensor ID, then ThreadContext, then an optional configured extractor. Leave ambiguous IDs unset. Exclude SDK diagnostics to prevent recursive logging.

Redact sensitive fields before buffering. Bound sample size, distinct fingerprints and queue capacity. A background worker sends batches with stable IDs, timeouts and bounded retries. Expose dropped-event counts. Record JVM metrics separately from errors.

## Collector

Group by environment, service, optional sensor ID and a versioned fingerprint derived from exception type, normalized message and relevant application frames. Keep instance identity on samples so restarts do not fragment issues.

Deduplicate retried batches before applying counts. Store occurrence totals, first and last timestamps, status history, limited samples and expiring metrics. Keep heartbeat freshness separate from sensor data freshness.

## Deployment

Start locally with synthetic data. Package UI assets locally. Before deployment to a shared network, verify transport encryption, ingestion authentication, dashboard permissions, retention and redaction with the deployment owner.
