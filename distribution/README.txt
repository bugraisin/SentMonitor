SentMonitor 1.0.0-local | Windows | JDK 21

Extract the entire ZIP to a writable directory. No Maven, Node.js or internet dependency is required to run the prebuilt JARs.

1. Start "java -jar sentmonitor-1.0.0-local.jar" from this directory.
2. Open http://127.0.0.1:8787 and wait for the dashboard.
3. Run "java -jar example.jar" in another terminal for the separate Spring Boot adapter.
4. Visit Services, Sensors, Runtime and Alerts. In Issues, filter by stream-adapter.
5. Stop either process with Ctrl+C in its terminal.

If local script policy permits, run .\Run.ps1 in PowerShell to start the dashboard and example together. Use .\Run.ps1 -Mongo for the optional MongoDB backend. This option needs Docker Compose with the mongo:7.0 image available. With restricted PowerShell, use the Java commands above. To use MongoDB, run "docker compose up -d --wait" first and append "--sentmonitor.mongo=mongodb://127.0.0.1:27817" to the server command. Use "docker compose stop" in this directory after closing the application. Do not run the workspace and ZIP copies at the same time.

The default file backend writes to .sentmonitor inside the working directory. To disable demo generation and isolate non-demo data, start the server manually with --sentmonitor.demo=false. The example always emits synthetic data. Pausing Simulator stops the built-in generator only.

The application is for local evaluation with synthetic data on a trusted machine. Both storage modes keep a bounded single-collector snapshot. There is no authentication or external access management. See docs for SDK integration and limits.
