package ma.emsi.smartlogistics.notification.web;

import ma.emsi.smartlogistics.notification.domain.Notification;

import java.time.Instant;
import java.util.Map;

public final class NotificationDtos {

    private NotificationDtos() {
    }

    public record NotificationResponse(Long id, String category, String channel, String recipient, String subject, String body,
                                       Long shipmentId, String trackingNumber, Notification.Status status, String error,
                                       Instant createdAt) {
        public static NotificationResponse of(Notification n) {
            return new NotificationResponse(n.getId(), n.getCategory(), n.getChannel().name(), n.getRecipient(), n.getSubject(),
                    n.getBody(), n.getShipmentId(), n.getTrackingNumber(), n.getStatus(), n.getError(), n.getCreatedAt());
        }
    }

    public record NotificationStats(long total, long sent, long failed, Map<String, Long> byCategory) {
    }
}
