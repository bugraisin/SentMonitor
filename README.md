# SentMonitor

SentMonitor helps Java developers investigate recurring failures across services and sensors. Its first goal is to turn thousands of repeated exceptions into one actionable issue with a count, a timeline and a small set of sanitized examples.

**Status** — Design stage. No runnable release yet.

## First demo

A simulator runs one adapter with 15 synthetic sensors. One sensor repeatedly fails to parse a message. A developer opens the issue list, finds the affected sensor and checks when the failure started, how often it occurred and what the JVM was doing at the time.

If the application omits the sensor ID, the issue stays visible at service level. If the collector goes offline, the adapter continues processing messages.

## Project guide

- [Requirements and acceptance scenarios](REQUIREMENTS.md)
- [Architecture and data flow](ARCHITECTURE.md)
- [Delivery milestones](ROADMAP.md)
- [Design decisions](DECISIONS.md)

## Public repository

Use synthetic examples in code, tests and issue reports. Keep production logs, connection details, internal libraries and private configuration outside this repository. The deployment target is a private network with no internet dependency at runtime.
