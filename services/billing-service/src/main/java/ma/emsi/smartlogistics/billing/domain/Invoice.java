package ma.emsi.smartlogistics.billing.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import ma.emsi.smartlogistics.starter.BusinessRuleException;

import java.math.BigDecimal;
import java.time.Instant;

/** Facture émise automatiquement à la livraison d'une expédition (une seule par expédition). */
@Entity
@Table(name = "invoices")
public class Invoice {

    public enum Status { ISSUED, PAID }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, length = 30)
    private String number;

    @Column(name = "shipment_id", nullable = false, unique = true)
    private Long shipmentId;

    @Column(name = "tracking_number", nullable = false, length = 30)
    private String trackingNumber;

    @Column(name = "client_id", nullable = false)
    private Long clientId;

    @Column(name = "client_name", nullable = false, length = 120)
    private String clientName;

    @Column(name = "client_email", length = 120)
    private String clientEmail;

    @Column(name = "route", nullable = false, length = 80)
    private String route;

    @Column(name = "weight_kg", nullable = false)
    private double weightKg;

    @Column(name = "service_level", nullable = false, length = 20)
    private String serviceLevel;

    @Column(name = "amount_ht", nullable = false, precision = 12, scale = 2)
    private BigDecimal amountHt;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal tva;

    @Column(name = "amount_ttc", nullable = false, precision = 12, scale = 2)
    private BigDecimal amountTtc;

    @Column(nullable = false, length = 3)
    private String currency = "MAD";

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Status status = Status.ISSUED;

    @Column(name = "delivered_at")
    private Instant deliveredAt;

    @Column(name = "issued_at", nullable = false)
    private Instant issuedAt;

    @Column(name = "paid_at")
    private Instant paidAt;

    protected Invoice() {
    }

    public Invoice(Long shipmentId, String trackingNumber, Long clientId, String clientName, String clientEmail, String route,
                   double weightKg, String serviceLevel, BigDecimal amountHt, BigDecimal tva, BigDecimal amountTtc,
                   Instant deliveredAt) {
        this.shipmentId = shipmentId;
        this.trackingNumber = trackingNumber;
        this.clientId = clientId;
        this.clientName = clientName;
        this.clientEmail = clientEmail;
        this.route = route;
        this.weightKg = weightKg;
        this.serviceLevel = serviceLevel;
        this.amountHt = amountHt;
        this.tva = tva;
        this.amountTtc = amountTtc;
        this.deliveredAt = deliveredAt;
        this.issuedAt = Instant.now();
    }

    public void assignNumber() {
        this.number = "FAC-%d-%06d".formatted(java.time.Year.now().getValue(), id);
    }

    public void markPaid() {
        if (status == Status.PAID) {
            throw new BusinessRuleException("La facture " + number + " est déjà réglée");
        }
        status = Status.PAID;
        paidAt = Instant.now();
    }

    public Long getId() { return id; }
    public String getNumber() { return number; }
    public Long getShipmentId() { return shipmentId; }
    public String getTrackingNumber() { return trackingNumber; }
    public Long getClientId() { return clientId; }
    public String getClientName() { return clientName; }
    public String getClientEmail() { return clientEmail; }
    public String getRoute() { return route; }
    public double getWeightKg() { return weightKg; }
    public String getServiceLevel() { return serviceLevel; }
    public BigDecimal getAmountHt() { return amountHt; }
    public BigDecimal getTva() { return tva; }
    public BigDecimal getAmountTtc() { return amountTtc; }
    public String getCurrency() { return currency; }
    public Status getStatus() { return status; }
    public Instant getDeliveredAt() { return deliveredAt; }
    public Instant getIssuedAt() { return issuedAt; }
    public Instant getPaidAt() { return paidAt; }
}
