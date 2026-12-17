# SentMonitor

A local issue monitor for Java 21 services. Group recurring Log4j2 events, inspect recent JVM readings and track sensor data freshness. The collector starts empty and listens on loopback. Use a trusted local machine because the API has no authentication.

## Run

Extract the ZIP and run `java -jar sentmonitor-1.0.0-local.jar` in the extracted directory. Open [SentMonitor](http://127.0.0.1:8787). Java 21 is the only runtime prerequisite for file storage.

1. Open **Services → Connect service** and copy the Maven dependency into the runnable module. The starter must be installed in your Maven repository first.
2. Enable `sentmonitor.enabled=true` in the local Spring profile and restart the application. The default collector is on the same host.
3. Verify the heartbeat in Services. Runtime shows the collector and connected JVMs. The first routed WARN or ERROR appears in Issues.
4. Optional sensor mappings, timeouts and Kafka metadata queries are under Integrations. Guides contains downloadable Markdown instructions.

## Build from source

Use JDK 21 and Node.js 20. In the repository root run

~~~powershell
Push-Location sentmonitor-ui
npm.cmd ci
npm.cmd run build
Pop-Location
.\mvnw.cmd clean install
java -jar sentmonitor-server/target/sentmonitor-1.0.0-local.jar
~~~

On Windows, where script policy permits, `.\Build-Release.ps1` builds and packages the distribution. The first build needs dependency access. The installation step also installs the Maven starter in your local repository.

## Storage and limits

The default file store uses `.sentmonitor/workspace-false.json` relative to the launch directory to preserve existing non-demo workspaces. Old generated data stays separate. For optional MongoDB run `docker compose up -d --wait` and append `--sentmonitor.mongo=mongodb://127.0.0.1:27817` to the Java command. Use one collector per store. Stop the server with Ctrl+C.

The collector supports 500 distinct issue keys per snapshot, three samples per group and 512 recent batch IDs. JVM readings are held in memory. The client has a bounded in-memory queue and no durable delivery guarantee.

## Integration

- [Spring Boot starter](docs/SDK_INTEGRATION.md)
- [Standalone guide for a coding assistant](docs/LLM_INTEGRATION.md)
- [Logging migration](docs/AI_MIGRATION_GUIDE.md)
- [Profiles and Kafka](docs/INTEGRATIONS.md)
