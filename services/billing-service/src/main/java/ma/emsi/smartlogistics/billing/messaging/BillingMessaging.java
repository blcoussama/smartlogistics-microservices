package ma.emsi.smartlogistics.billing.messaging;

import ma.emsi.smartlogistics.billing.service.InvoiceService;
import ma.emsi.smartlogistics.events.NotificationMessage;
import ma.emsi.smartlogistics.events.ShipmentEvent;
import ma.emsi.smartlogistics.events.Topics;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.util.backoff.FixedBackOff;

import java.time.Instant;
import java.util.UUID;

/** Entrée Kafka (expéditions livrées) et sortie RabbitMQ (facture disponible). */
public final class BillingMessaging {

    private BillingMessaging() {
    }

    @Configuration
    static class Config {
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

    @Component
    static class ShipmentEventsListener {
        private final InvoiceService invoices;

        ShipmentEventsListener(InvoiceService invoices) {
            this.invoices = invoices;
        }

        @KafkaListener(topics = Topics.SHIPMENT_EVENTS, groupId = "billing-service")
        void onEvent(ShipmentEvent event) {
            invoices.onShipmentEvent(event);
        }
    }

    @Component
    static class InvoiceNotifier {
        private static final Logger log = LoggerFactory.getLogger(InvoiceNotifier.class);
        private final RabbitTemplate rabbit;

        InvoiceNotifier(RabbitTemplate rabbit) {
            this.rabbit = rabbit;
        }

        @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
        void onIssued(InvoiceIssued i) {
            if (i.clientEmail() == null) {
                return;
            }
            String body = """
                    Bonjour %s,

                    Votre expédition %s a été livrée. La facture %s, d'un montant de %s MAD TTC, est disponible
                    dans votre espace client (rubrique Factures, téléchargement PDF).

                    SmartLogistics""".formatted(i.clientName(), i.trackingNumber(), i.number(), i.amountTtc());
            try {
                rabbit.convertAndSend(Topics.NOTIFICATIONS_EXCHANGE, "invoice.issued", new NotificationMessage(
                        UUID.randomUUID().toString(), "INVOICE_ISSUED", i.clientEmail(), "Facture " + i.number() + " disponible",
                        body, i.shipmentId(), i.trackingNumber(), Instant.now()));
            } catch (AmqpException ex) {
                log.error("Notification de facture non envoyée ({}) : {}", i.number(), ex.getMessage());
            }
        }
    }
}
