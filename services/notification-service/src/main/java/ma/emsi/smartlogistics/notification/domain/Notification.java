package ma.emsi.smartlogistics.notification.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/** Trace d'une notification envoyée (ou en échec) : journal consultable dans l'application. */
@Entity
@Table(name = "notifications")
public class Notification {

    public enum Channel { EMAIL }

    public enum Status { SENT, FAILED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "message_id", nullable = false, unique = true, length = 60)
    private String messageId;

    @Column(nullable = false, length = 40)
    private String category;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Channel channel = Channel.EMAIL;

    @Column(nullable = false, length = 120)
    private String recipient;

    @Column(nullable = false, length = 200)
    private String subject;

    @Column(nullable = false, columnDefinition = "text")
    private String body;

    @Column(name = "shipment_id")
    private Long shipmentId;

    @Column(name = "tracking_number", length = 30)
    private String trackingNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Status status;

    @Column(length = 255)
    private String error;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected Notification() {
    }

    public Notification(String messageId, String category, String recipient, String subject, String body, Long shipmentId,
                        String trackingNumber) {
        this.messageId = messageId;
        this.category = category;
        this.recipient = recipient;
        this.subject = subject;
        this.body = body;
        this.shipmentId = shipmentId;
        this.trackingNumber = trackingNumber;
        this.createdAt = Instant.now();
    }

    public void sent() {
        this.status = Status.SENT;
    }

    public void failed(String error) {
        this.status = Status.FAILED;
        this.error = error == null ? null : error.substring(0, Math.min(255, error.length()));
    }

    public Long getId() { return id; }
    public String getMessageId() { return messageId; }
    public String getCategory() { return category; }
    public Channel getChannel() { return channel; }
    public String getRecipient() { return recipient; }
    public String getSubject() { return subject; }
    public String getBody() { return body; }
    public Long getShipmentId() { return shipmentId; }
    public String getTrackingNumber() { return trackingNumber; }
    public Status getStatus() { return status; }
    public String getError() { return error; }
    public Instant getCreatedAt() { return createdAt; }
}
