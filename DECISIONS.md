# Design decisions

| Decision | Reason |
| --- | --- |
| Group errors and retain limited examples | Developers need frequency and context without a full log archive. |
| Make sensor identity optional | Existing applications may omit the ID on some paths. |
| Push summaries from an embedded SDK | Services can report symptoms without requiring host agents or inbound monitoring endpoints. |
| Keep integrations independent of private libraries | The public simulator and tests must work without company code. |
| Use English throughout the project | Contributors can share code, UI labels and documentation consistently. |

## Proposals to validate

Start with MongoDB for issue storage and React with TypeScript for the dashboard. Measure event rates and document sizes before choosing retention defaults. Validate the actual logging backend and context propagation in a sample application before recommending integration changes.
