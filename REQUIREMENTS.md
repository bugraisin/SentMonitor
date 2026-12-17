# MVP requirements

The primary workflow is investigating failures. Service monitoring provides context for that investigation.

## Acceptance scenarios

| Scenario | Expected result |
| --- | --- |
| One sensor emits 10,000 identical errors with no delivery loss | One issue records 10,000 occurrences and a bounded number of samples. |
| Two sensors emit the same exception | Each sensor has its own issue. |
| A log has no reliable sensor identity | The issue belongs to the service. No sensor is inferred from a previous event on the same thread. |
| A batch is retried after a lost response | Counts remain unchanged for duplicate deliveries within the retry window. |
| An issue recurs after resolution | The issue reopens and preserves its history. |
| A service sends heartbeats without sensor events | The service is reachable. Unobserved sensors have unknown health. |
| The collector is unavailable and the queue fills | Application threads continue. SDK memory stays bounded and dropped events are counted. |
| A sample contains a configured sensitive value | The value is removed before transmission, including in exception messages. |
| Internet access is disabled | The packaged collector runs with local assets and services. |

## Developer experience

Use an English, compact interface with readable tables, keyboard navigation and text labels for status. Filter issues by environment, service, sensor, severity and state. Show first and last occurrence, sample stack traces and nearby JVM measurements with timestamps.

## Boundaries

Exclude full log archiving, raw sensor payloads, Jira automation and infrastructure-wide network inspection. A producer acknowledgment alone cannot establish successful downstream processing.
