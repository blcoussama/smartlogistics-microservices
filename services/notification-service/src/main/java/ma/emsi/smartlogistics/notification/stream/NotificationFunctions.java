package ma.emsi.smartlogistics.notification.stream;

import ma.emsi.smartlogistics.events.NotificationMessage;
import ma.emsi.smartlogistics.events.TrackingAlert;
import ma.emsi.smartlogistics.notification.service.NotificationService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * Fonctions Spring Cloud Function, indépendantes du broker : le liaison se fait dans application.yml
 * ({@code notify-in-0} → échange RabbitMQ « notifications », {@code delayAlert-in-0} → topic Kafka « tracking.alerts »).
 */
@Configuration
public class NotificationFunctions {

    private static final DateTimeFormatter HOUR = DateTimeFormatter.ofPattern("dd/MM/yyyy à HH:mm", Locale.FRANCE)
            .withZone(ZoneId.of("Africa/Casablanca"));

    @Bean
    public Consumer<NotificationMessage> notify(NotificationService service) {
        return service::handle;
    }

    @Bean
    public Consumer<TrackingAlert> delayAlert(NotificationService service) {
        return alert -> {
            if (alert.clientEmail() == null) {
                return;
            }
            service.handle(toMessage(alert));
        };
    }

    static NotificationMessage toMessage(TrackingAlert a) {
        String body = """
                Bonjour,

                Votre expédition %s risque d'arriver en retard : il reste environ %.0f km et l'arrivée est estimée
                le %s, soit environ %d minutes après l'heure prévue (%s).

                Nos équipes suivent la livraison en temps réel. Merci de votre compréhension.

                SmartLogistics""".formatted(a.trackingNumber(), a.remainingKm(), HOUR.format(a.estimatedArrival()),
                a.delayMinutes(), HOUR.format(a.plannedDeliveryAt()));
        return new NotificationMessage("alert-" + a.alertId(), "DELAY_RISK", a.clientEmail(),
                "Expédition " + a.trackingNumber() + " : risque de retard", body, a.shipmentId(), a.trackingNumber(), Instant.now());
    }
}
