# SentMonitor

SentMonitor helps Java developers investigate recurring failures across services and sensors. Its first goal is to turn thousands of repeated exceptions into one actionable issue with a count, a timeline and a small set of sanitized examples.

**Status** — Local prototype. The Java core, Log4j2 appender and simulator run in one process. The collector, persistence, Spring Boot starter and React/TypeScript dashboard are planned.

## Run locally

Use JDK 21. The first build downloads Maven and dependencies. In PowerShell run

~~~powershell
.\mvnw.cmd clean verify
java -jar sentmonitor-simulator/target/sentmonitor-simulator.jar
~~~

On Linux or macOS use `./mvnw clean verify`. For offline execution keep the generated `dependency/` directory next to the simulator JAR.

Expected output

~~~text
15 synthetic sensors | sample-adapter
ERROR   S-07       10000 events | 3 samples | Cannot parse message id 1
WARN    service        1 events | 1 samples | Input queue high
Dropped events: 0
~~~

The demo reads the Log4j2 `sensorId` context field. It ignores INFO and lower levels, groups numbered message IDs and retains the first three samples per issue. The configured redaction list matches literal values only. Use synthetic data.

The appender currently aggregates synchronously in memory. Once the issue limit is reached, existing counters continue to update and new keys increment the dropped-event counter. Restarting clears the store.

## Target dashboard workflow

A simulator runs one adapter with 15 synthetic sensors. One sensor repeatedly fails to parse a message. A developer opens the issue list, finds the affected sensor and checks when the failure started, how often it occurred and what the JVM was doing at the time.

If the application omits the sensor ID, the issue stays visible at service level. If the collector goes offline, the adapter continues processing messages.

## Project guide

- [Requirements and acceptance scenarios](REQUIREMENTS.md)
- [Architecture and data flow](ARCHITECTURE.md)
- [Delivery milestones](ROADMAP.md)
- [Design decisions](DECISIONS.md)

## Public repository

Use synthetic examples in code, tests and issue reports. Keep production logs, connection details, internal libraries and private configuration outside this repository. The deployment target is a private network with no internet dependency at runtime.
