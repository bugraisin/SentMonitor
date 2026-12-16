# Roadmap

## 1. Prove issue grouping locally

- [x] Bootstrap the Java 21 Maven build and test suite.
- [x] Simulate 15 sensors with one repeatedly failing sensor.
- [x] Test grouping, missing IDs, redaction and bounded sample retention.

## 2. Deliver the first end-to-end issue

- [ ] Integrate the Spring Boot starter and Log4j2 adapter.
- [x] Send asynchronous batches to the collector and persist issues in MongoDB.
- [ ] Test retries, duplicate delivery, outages and recovery under load.

## 3. Make failures easy to investigate

- [x] Build the issue list, detail view and status actions.
- [ ] Add durable status history.
- [x] Measure collector CPU, heap, garbage collection and threads.
- [ ] Add remote application metrics and heartbeat.
- [ ] Package a local Docker Compose demo and test offline startup with preloaded images.
- [ ] Publish an English logging and SDK migration guide with examples for code assistants.

## Later

Evaluate application-level TCP, UDP and Kafka measurements after the core workflow is usable. Revisit Jira integration when the team has validated the issue lifecycle.
