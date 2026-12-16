# SentMonitor

SentMonitor helps Java developers investigate recurring failures across services and sensors. Its first goal is to turn thousands of repeated exceptions into one actionable issue with a count, a timeline and a small set of sanitized examples.

**Status** — Local demo with a Spring Boot collector, MongoDB, a React and TypeScript dashboard and a separate Log4j2 simulator. Use synthetic data only. The local API has no authentication.

## Start the dashboard

Use JDK 21, Node.js 20 with npm, and Docker Compose. From the repository root in PowerShell run

~~~powershell
docker compose up -d --wait
Push-Location sentmonitor-ui
npm.cmd ci
npm.cmd run build
Pop-Location
.\mvnw.cmd clean verify
java -jar sentmonitor-server/target/sentmonitor.jar --sentmonitor.mongo=mongodb://127.0.0.1:27817
~~~

Open [SentMonitor](http://127.0.0.1:8787). The UI is bundled into the server JAR during the Maven build. Stop the server with Ctrl+C before rebuilding on Windows. Use `docker compose stop` to stop MongoDB without deleting its volume. Omit the Mongo argument to use a local JSON file instead.

The first build and Docker pull need network access. The packaged server and preloaded MongoDB image run locally. The demo generates samples every 15 seconds. Pause it under **Simulator** to examine an issue without new events. Resolve an issue, then generate another matching event to reopen it.

**Runtime** samples the collector JVM every five seconds. Sensor and adapter failures are simulated. The time selector controls the chart, while the issue table displays cumulative totals. The dashboard polls every five seconds.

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
