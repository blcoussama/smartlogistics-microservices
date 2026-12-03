package ma.emsi.smartlogistics.shipment.messaging;

import ma.emsi.smartlogistics.events.NotificationMessage;
import ma.emsi.smartlogistics.events.ShipmentEvent;
import ma.emsi.smartlogistics.events.Topics;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.UUID;

/**
 * Communication asynchrone, publiée seulement après le commit (aucun événement pour une transaction annulée) :
 * <ul>
 *   <li>Kafka {@code shipment.events} : le fait métier, consommé par fleet, billing, tracking, report ;</li>
 *   <li>RabbitMQ {@code notifications} : la commande « prévenir le client », consommée par notification-service.</li>
 * </ul>
 */
@Component
public class ShipmentEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(ShipmentEventPublisher.class);
    private static final DateTimeFormatter FR = DateTimeFormatter.ofPattern("dd/MM/yyyy à HH:mm", Locale.FRANCE)
            .withZone(ZoneId.of("Africa/Casablanca"));

    private final KafkaTemplate<String, Object> kafka;
    private final RabbitTemplate rabbit;

    public ShipmentEventPublisher(KafkaTemplate<String, Object> kafka, RabbitTemplate rabbit) {
        this.kafka = kafka;
        this.rabbit = rabbit;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publish(ShipmentChanged changed) {
        ShipmentEvent e = changed.event();
        kafka.send(Topics.SHIPMENT_EVENTS, String.valueOf(e.shipmentId()), e)
                .whenComplete((r, ex) -> {
                    if (ex != null) {
                        log.error("Échec de publication Kafka de {} ({})", e.type(), e.trackingNumber(), ex);
                    } else {
                        log.info("Kafka ← {} {} (partition {}, offset {})", e.type(), e.trackingNumber(),
                                r.getRecordMetadata().partition(), r.getRecordMetadata().offset());
                    }
                });
        notifyClient(e);
    }

    private void notifyClient(ShipmentEvent e) {
        if (e.clientEmail() == null || ShipmentEvent.DELAYED.equals(e.type())) {
            return;
        }
        String subject = "Expédition " + e.trackingNumber() + " : " + label(e);
        String body = """
                Bonjour %s,

                %s

                Trajet : %s → %s · %s kg · service %s
                Livraison prévue : %s%s

                SmartLogistics""".formatted(e.clientName(), sentence(e), e.originCity(), e.destinationCity(),
                (int) e.weightKg(), e.serviceLevel(), FR.format(e.plannedDeliveryAt()),
                e.price() != null ? "\nMontant : " + e.price() + " MAD TTC" : "");
        NotificationMessage msg = new NotificationMessage(UUID.randomUUID().toString(), "SHIPMENT_" + e.status(),
                e.clientEmail(), subject, body, e.shipmentId(), e.trackingNumber(), Instant.now());
        try {
            rabbit.convertAndSend(Topics.NOTIFICATIONS_EXCHANGE, "shipment." + e.status().name().toLowerCase(), msg);
        } catch (AmqpException ex) {
            log.error("Notification RabbitMQ non envoyée pour {} : {}", e.trackingNumber(), ex.getMessage());
        }
    }

    private static String label(ShipmentEvent e) {
        return switch (e.status()) {
            case CREATED -> "enregistrée";
            case ASSIGNED -> "prise en charge planifiée";
            case PICKED_UP -> "colis enlevé";
            case IN_TRANSIT -> "en route";
            case DELIVERED -> "livrée";
            case CANCELLED -> "annulée";
        };
    }

    private static String sentence(ShipmentEvent e) {
        return switch (e.status()) {
            case CREATED -> "Votre expédition a bien été enregistrée.";
            case ASSIGNED -> "Un véhicule et un chauffeur ont été affectés à votre expédition.";
            case PICKED_UP -> "Votre colis a été enlevé par notre chauffeur.";
            case IN_TRANSIT -> "Votre colis est en route vers sa destination. Suivez-le en direct dans l'application.";
            case DELIVERED -> "Votre colis a été livré. Merci de votre confiance.";
            case CANCELLED -> "Votre expédition a été annulée.";
        };
    }
}
