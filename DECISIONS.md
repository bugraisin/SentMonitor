# Design decisions

| Decision | Reason |
| --- | --- |
| Group errors and retain limited examples | Developers need frequency and context without a full log archive. |
| Make sensor identity optional | Existing applications may omit the ID on some paths. |
| Push summaries from an embedded SDK | Services can report symptoms without requiring host agents or inbound monitoring endpoints. |
| Keep integrations independent of private libraries | The public simulator and tests must work without company code. |
| Use English throughout the project | Contributors can share code, UI labels and documentation consistently. |
| Build the dashboard in React and TypeScript | Use typed UI components for issue and sensor views. |

## Local storage

MongoDB and the file backend store one bounded snapshot for local evaluation. A separate sample process verifies the Log4j2 Core backend. Recheck additivity and asynchronous context propagation in each target application.

## Proposals to validate

Evaluate MongoDB for issue storage. Measure event rates and document sizes before choosing retention defaults. Validate the actual logging backend and context propagation in a sample application before recommending integration changes.
