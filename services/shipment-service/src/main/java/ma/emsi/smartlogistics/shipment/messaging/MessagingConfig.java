package ma.emsi.smartlogistics.shipment.messaging;

import ma.emsi.smartlogistics.events.Topics;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

/** Topics Kafka (3 partitions, clé = expédition : l'ordre des événements d'une expédition est garanti) et échange RabbitMQ. */
@Configuration
public class MessagingConfig {

    @Bean
    NewTopic shipmentEventsTopic() {
        return TopicBuilder.name(Topics.SHIPMENT_EVENTS).partitions(3).replicas(1).build();
    }

    @Bean
    NewTopic trackingAlertsTopic() {
        return TopicBuilder.name(Topics.TRACKING_ALERTS).partitions(3).replicas(1).build();
    }

    @Bean
    TopicExchange notificationsExchange() {
        return new TopicExchange(Topics.NOTIFICATIONS_EXCHANGE, true, false);
    }

    @Bean
    MessageConverter jsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }

    @Bean
    DefaultErrorHandler kafkaErrorHandler() {
        return new DefaultErrorHandler(new FixedBackOff(1000L, 3L));
    }
}
