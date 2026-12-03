package ma.emsi.smartlogistics.shipment.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import ma.emsi.smartlogistics.events.ShipmentStatus;

import java.time.Instant;

/** Étape de l'historique d'une expédition (qui, quand, quel statut). */
@Entity
@Table(name = "shipment_history")
public class ShipmentHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "shipment_id")
    private Shipment shipment;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ShipmentStatus status;

    @Column(name = "changed_by", nullable = false, length = 60)
    private String changedBy;

    @Column(length = 255)
    private String comment;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    protected ShipmentHistory() {
    }

    ShipmentHistory(Shipment shipment, ShipmentStatus status, String changedBy, String comment) {
        this.shipment = shipment;
        this.status = status;
        this.changedBy = changedBy;
        this.comment = comment;
        this.occurredAt = Instant.now();
    }

    public Long getId() { return id; }
    public ShipmentStatus getStatus() { return status; }
    public String getChangedBy() { return changedBy; }
    public String getComment() { return comment; }
    public Instant getOccurredAt() { return occurredAt; }
}
