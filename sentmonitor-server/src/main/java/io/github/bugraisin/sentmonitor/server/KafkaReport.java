package io.github.bugraisin.sentmonitor.server;

import org.apache.kafka.clients.admin.*;
import org.apache.kafka.common.TopicPartition;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.TimeUnit;

final class KafkaReport {
    record Row(String topic, int partitions, long endOffset, Long lag) {}

    static List<Row> read(Integrations.Profile p, String allowed) throws Exception {
        Integrations.validate(p);
        Set<String> topics = p.topics();
        if (topics.isEmpty() || p.brokers().isBlank() || !allowed.equals(p.brokers()))
            throw new IllegalArgumentException("Choose configured brokers and at least one topic");
        Admin admin = Admin.create(Map.of("bootstrap.servers",allowed, "request.timeout.ms",3000,
                "default.api.timeout.ms",5000, "retries",1, "client.id","sentmonitor-local"));
        try {
            var metadata = admin.describeTopics(topics).allTopicNames().get(6, TimeUnit.SECONDS);
            Map<TopicPartition,OffsetSpec> offsets = new LinkedHashMap<>();
            for (var topic : metadata.values()) for (var partition : topic.partitions())
                offsets.put(new TopicPartition(topic.name(), partition.partition()), OffsetSpec.latest());
            var ends = admin.listOffsets(offsets).all().get(6,TimeUnit.SECONDS);
            Map<TopicPartition,org.apache.kafka.clients.consumer.OffsetAndMetadata> group = p.group().isEmpty()
                ? Map.of() : admin.listConsumerGroupOffsets(p.group()).partitionsToOffsetAndMetadata().get(6,TimeUnit.SECONDS);
            List<Row> result = new ArrayList<>();
            for (String topic : topics) {
                long sum=0, lag=0;
                boolean known=true;
                for (var part : metadata.get(topic).partitions()) {
                    var tp = new TopicPartition(topic,part.partition());
                    long end = ends.get(tp).offset();
                    sum += end;
                    var committed = group.get(tp);
                    if (committed==null || committed.offset()>end) known=false;
                    else lag += end-committed.offset();
                }
                result.add(new Row(topic,metadata.get(topic).partitions().size(),sum,known ? lag : null));
            }
            return result;
        } finally { admin.close(Duration.ofSeconds(1)); }
    }
}
