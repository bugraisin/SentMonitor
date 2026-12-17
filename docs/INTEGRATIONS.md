# Monitoring profiles

Open **Integrations**. Create one profile per environment and SDK service name. An instance is registered by the starter when it sends a heartbeat. A profile by itself creates no connection. IDs are case sensitive.

- Use **Add SDK sensors** to copy observed IDs or **Add row** for manual configuration. Use the IDs reported by the adapter. A sensor can have a TCP or UDP endpoint per profile. A host and port are optional together.
- For one topic, set **Default topic**. Keep row overrides empty.
- For separate topics, fill each row's **Topic override**. A mixture of shared and individual topics works too. The report deduplicates effective topic names.
- **Save profile** persists mappings and activates heartbeat and data timeouts without restarting the collector. A timeout cannot detect an unseen source until the first observation. Endpoint labels do not open device sockets or reconfigure adapters. The Sensors table joins the mapping to observations by environment, service and sensor ID.
- **Export YAML** writes one profile. **Import YAML** opens a new draft, which must be saved. Only this schema is accepted. Do not upload a complete application configuration or include credentials.

## Kafka

Broker addresses and consumer groups can stay blank until known. **Read Kafka** makes a one-time metadata and offset query for the form's effective topics. It does not subscribe, read payloads, publish records or advance the consumer group. Missing offsets display as Unknown. The sum of end offsets is not a count of retained records.

This local build supports one allowed PLAINTEXT broker list per collector. Default is `127.0.0.1:29092`. A different list can be stored as inventory. To permit reads on another trusted development broker, set `sentmonitor.kafka-brokers` when starting the collector. Leave it empty to disable Kafka reads. Do not use this local API on shared networks. SASL and TLS are not implemented.
