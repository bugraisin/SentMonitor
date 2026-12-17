# Monitoring profiles

Open **Integrations**. Create one profile per environment and SDK service name. An instance is registered by the starter when it sends a heartbeat. A profile by itself creates no connection. IDs are case sensitive.

- Use **Create 15 sensor rows** for a blank list or **Add SDK sensors** to copy observed IDs. Replace example IDs with the same IDs used in the adapter. A sensor can have a TCP or UDP endpoint per profile. A host and port are optional together.
- For one topic, set **Default topic**. Keep row overrides empty.
- For separate topics, fill each row's **Topic override**. A mixture of shared and individual topics works too. The report deduplicates effective topic names.
- **Save profile** persists mappings and activates heartbeat and data timeouts without restarting the collector. A timeout cannot detect an unseen source until the first observation. Endpoint labels do not open device sockets or reconfigure adapters. The Sensors table joins the mapping to observations by environment, service and sensor ID.
- **Export YAML** writes one profile. **Import YAML** opens a new draft, which must be saved. Only this schema is accepted. Do not upload a complete application configuration or include credentials.

## Kafka

Broker addresses and consumer groups can stay blank until known. **Read Kafka** makes a one-time metadata and offset query for the form's effective topics. It does not subscribe, read payloads, publish records or advance the consumer group. Missing offsets display as Unknown. The sum of end offsets is not a count of retained records.

This local build supports one allowed PLAINTEXT broker list per collector. Default is `127.0.0.1:29092`. A different list can be stored as inventory. To permit reads on another trusted development broker, set `sentmonitor.kafka-brokers` when starting the collector. Leave it empty to disable Kafka reads. Do not use this local API on shared networks. SASL and TLS are not implemented.

## Reproduce the local lab

Run only in a fresh SentMonitor demo project with no other clients using the lab group. Use Docker Compose with apache/kafka:3.8.0. Wait until the Kafka server has started after the first command.

~~~powershell
docker compose -p sentmonitor-lab -f compose.kafka.yaml up -d
foreach ($topic in @('demo.shared','demo.sensor.01','demo.sensor.02')) {
    docker compose -p sentmonitor-lab -f compose.kafka.yaml exec -T demo-broker /opt/kafka/bin/kafka-topics.sh --bootstrap-server 127.0.0.1:29092 --create --topic $topic --partitions 1 --replication-factor 1
}
docker compose -p sentmonitor-lab -f compose.kafka.yaml exec -T demo-broker /opt/kafka/bin/kafka-producer-perf-test.sh --topic demo.shared --num-records 20 --record-size 32 --throughput -1 --producer-props bootstrap.servers=127.0.0.1:29092
docker compose -p sentmonitor-lab -f compose.kafka.yaml exec -T demo-broker /opt/kafka/bin/kafka-consumer-groups.sh --bootstrap-server 127.0.0.1:29092 --group demo-reader --topic demo.shared --reset-offsets --to-offset 5 --execute
~~~

Choose **Load Kafka demo** then **Read Kafka**. The expected shared topic lag is 15. The per-sensor topic has no committed offset. Run `.\mvnw.cmd test "-Dlab=true"` in the source repository to include this fixture in automated tests. The lab is optional. Stop it with `docker compose -p sentmonitor-lab -f compose.kafka.yaml stop`.
