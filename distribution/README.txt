SentMonitor | Java 21

1. Extract the ZIP to a writable directory.
2. Run java -jar sentmonitor-1.0.0-local.jar
3. Open http://127.0.0.1:8787 and follow Services > Connect service.
4. Use Guides for the starter instructions and downloadable Markdown.
5. Press Ctrl+C to stop.

The collector starts with no generated data. The default file store is relative to the working directory. Use the same directory on subsequent launches. The SDK starter must be available in your application's Maven repository. No Docker installation is required for file storage.

For optional MongoDB run docker compose up -d --wait and append --sentmonitor.mongo=mongodb://127.0.0.1:27817 to the Java command. The local API has no authentication. Use only on a trusted machine.
