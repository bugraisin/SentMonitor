# SentMonitor

SentMonitor helps Java developers investigate recurring failures across services and sensors. Its first goal is to turn thousands of repeated exceptions into one actionable issue with a count, a timeline and a small set of sanitized examples.

**1.0.0-local** — A local release for evaluating Java 21 services. The dark dashboard includes issue investigation, service heartbeats, sensor counters, JVM history, active alerts, a simulator and JSON export. The sun or moon button saves a theme preference in this browser. Use synthetic data on a trusted machine. The local API has no authentication.

### Quick start

With Java 21, extract the prebuilt ZIP and run `java -jar sentmonitor-1.0.0-local.jar`. Open [the local dashboard](http://127.0.0.1:8787). In a second terminal run `java -jar example.jar` for a Spring Boot 3.4.0 application with 15 synthetic sensors. The packaged PowerShell script `Run.ps1` starts both. The example intentionally logs errors and sends grouped, masked samples. The server also has its own independent demo generator.

To create a fresh ZIP from source on Windows, run `.\Build-Release.ps1` with Java 21 and Node.js 20 installed. It builds the UI, verifies the reactor, installs the SDK into your local Maven repository and writes the distribution into `release/`.

- [Spring Boot starter and telemetry API](docs/SDK_INTEGRATION.md)
- [Standalone guide for your application's coding assistant](docs/LLM_INTEGRATION.md)
- [Monitoring profiles and Kafka lab](docs/INTEGRATIONS.md)
- [Logging migration guide for code assistants](docs/AI_MIGRATION_GUIDE.md)

## Start the dashboard

Use JDK 21, Node.js 20 with npm, and Docker Compose. From the repository root in PowerShell run

~~~powershell
docker compose up -d --wait
Push-Location sentmonitor-ui
npm.cmd ci
npm.cmd run build
Pop-Location
.\mvnw.cmd clean verify
java -jar sentmonitor-server/target/sentmonitor-1.0.0-local.jar --sentmonitor.mongo=mongodb://127.0.0.1:27817
~~~

Open [SentMonitor](http://127.0.0.1:8787). The UI is bundled into the server JAR during the Maven build. Stop the server with Ctrl+C before rebuilding on Windows. Use `docker compose stop` to stop MongoDB without deleting its volume. Omit the Mongo argument to use a local JSON file instead.

The first build and Docker pull need network access. The packaged server and preloaded MongoDB image run locally. The demo generates samples every 15 seconds. Pause it under **Simulator** to examine an issue without new events. Resolve an issue, then generate another matching event to reopen it.

**Runtime** shows the collector or a reporting SDK instance. Each retains 120 readings in memory. Services time out after 20 seconds without a heartbeat. Flow counters come from explicit application calls, not passive traffic capture. Sensor and adapter failures in the example are synthetic. The time selector controls the chart, while the table displays cumulative totals. The dashboard polls every five seconds.

## Send a batch from another JVM

With the collector running, use a second terminal in the repository root.

~~~powershell
java -jar sentmonitor-simulator/target/sentmonitor-simulator.jar --publish
~~~

Filter by `sample-adapter` to see the grouped exception and service-level warning. Each invocation creates a fresh batch. The HTTP sender retries a transient failure twice with the same batch ID. The server remembers the most recent 512 IDs. Failed deliveries after retries increment the sender loss counter. There is no durable client queue.

The local collector is single-process and stores one bounded snapshot in MongoDB. It accepts up to 500 distinct issue keys and three examples per issue per batch. Chart buckets use the last occurrence time in each group. This storage model is for local evaluation only.

## Run the standalone simulator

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

## Dashboard workflow

A simulator runs one adapter with 15 synthetic sensors. One sensor repeatedly fails to parse a message. A developer opens the issue list, finds the affected sensor and checks when the failure started, how often it occurred and what the JVM was doing at the time.

If the application omits the sensor ID, the issue stays visible at service level. If the collector goes offline, the adapter continues processing messages.

## Project guide

- [Requirements and acceptance scenarios](REQUIREMENTS.md)
- [Architecture and data flow](ARCHITECTURE.md)
- [Delivery milestones](ROADMAP.md)
- [Design decisions](DECISIONS.md)

## Public repository

Use synthetic examples in code, tests and issue reports. Keep production logs, connection details, internal libraries and private configuration outside this repository. The deployment target is a private network with no internet dependency at runtime.
