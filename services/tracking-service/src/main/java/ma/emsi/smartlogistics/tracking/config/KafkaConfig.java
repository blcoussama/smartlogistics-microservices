package ma.emsi.smartlogistics.tracking.config;

import ma.emsi.smartlogistics.events.Topics;
import ma.emsi.smartlogistics.tracking.streams.TrackingTopology;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.streams.StreamsBuilder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.annotation.EnableKafkaStreams;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

/** Topics (3 partitions chacun : co-partitionnement exigé par la jointure flux × table) et topologie Kafka Streams. */
@Configuration
@EnableKafkaStreams
public class KafkaConfig {

    @Bean
    NewTopic shipmentEvents() {
        return TopicBuilder.name(Topics.SHIPMENT_EVENTS).partitions(3).replicas(1).build();
    }

    @Bean
    NewTopic trackingPositions() {
        return TopicBuilder.name(Topics.TRACKING_POSITIONS).partitions(3).replicas(1).build();
    }

    @Bean
    NewTopic trackingLive() {
        return TopicBuilder.name(Topics.TRACKING_LIVE).partitions(3).replicas(1).build();
    }

    @Bean
    NewTopic trackingAlerts() {
        return TopicBuilder.name(Topics.TRACKING_ALERTS).partitions(3).replicas(1).build();
    }

    @Autowired
    void topology(StreamsBuilder builder) {
        TrackingTopology.build(builder);
    }

    @Bean
    DefaultErrorHandler kafkaErrorHandler() {
        return new DefaultErrorHandler(new FixedBackOff(1000L, 3L));
    }
}
