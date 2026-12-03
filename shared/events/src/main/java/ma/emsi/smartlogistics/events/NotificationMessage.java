package ma.emsi.smartlogistics.events;

import java.time.Instant;

/** Message de notification acheminé par RabbitMQ (échange {@link Topics#NOTIFICATIONS_EXCHANGE}). */
public record NotificationMessage(
        String id,
        String category,
        String recipientEmail,
        String subject,
        String body,
        Long shipmentId,
        String trackingNumber,
        Instant createdAt) {
}
