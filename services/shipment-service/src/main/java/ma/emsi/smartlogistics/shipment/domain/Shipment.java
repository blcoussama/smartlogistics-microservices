package ma.emsi.smartlogistics.shipment.domain;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import ma.emsi.smartlogistics.events.ShipmentStatus;
import ma.emsi.smartlogistics.starter.BusinessRuleException;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Expédition : un colis (ou lot) confié par un client, transporté d'une ville à une autre. */
@Entity
@Table(name = "shipments")
public class Shipment {

    public enum ServiceLevel { STANDARD, EXPRESS }

    /** Transitions autorisées (machine à états). */
    private static final Map<ShipmentStatus, Set<ShipmentStatus>> TRANSITIONS = Map.of(
            ShipmentStatus.CREATED, EnumSet.of(ShipmentStatus.ASSIGNED, ShipmentStatus.CANCELLED),
            ShipmentStatus.ASSIGNED, EnumSet.of(ShipmentStatus.PICKED_UP, ShipmentStatus.CANCELLED),
            ShipmentStatus.PICKED_UP, EnumSet.of(ShipmentStatus.IN_TRANSIT),
            ShipmentStatus.IN_TRANSIT, EnumSet.of(ShipmentStatus.DELIVERED),
            ShipmentStatus.DELIVERED, EnumSet.noneOf(ShipmentStatus.class),
            ShipmentStatus.CANCELLED, EnumSet.noneOf(ShipmentStatus.class));

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tracking_number", unique = true, length = 30)
    private String trackingNumber;

    @Column(name = "client_id", nullable = false)
    private Long clientId;

    @Column(name = "client_name", nullable = false, length = 120)
    private String clientName;

    @Column(name = "client_email", length = 120)
    private String clientEmail;

    @Column(name = "client_verified", nullable = false)
    private boolean clientVerified;

    @Enumerated(EnumType.STRING)
    @Column(name = "origin_city", nullable = false, length = 30)
    private City originCity;

    @Enumerated(EnumType.STRING)
    @Column(name = "destination_city", nullable = false, length = 30)
    private City destinationCity;

    @Column(name = "distance_km", nullable = false)
    private double distanceKm;

    @Column(name = "weight_kg", nullable = false)
    private double weightKg;

    @Column(length = 255)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "service_level", nullable = false, length = 20)
    private ServiceLevel serviceLevel;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ShipmentStatus status = ShipmentStatus.CREATED;

    @Column(name = "vehicle_id")
    private Long vehicleId;

    @Column(name = "driver_id")
    private Long driverId;

    @Column(name = "price_ht", precision = 12, scale = 2)
    private BigDecimal priceHt;

    @Column(name = "price_ttc", precision = 12, scale = 2)
    private BigDecimal priceTtc;

    @Column(name = "pricing_source", length = 20)
    private String pricingSource;

    @Column(name = "planned_delivery_at", nullable = false)
    private Instant plannedDeliveryAt;

    @Column(name = "delivered_at")
    private Instant deliveredAt;

    @Column(nullable = false)
    private boolean delayed;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @OneToMany(mappedBy = "shipment", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("occurredAt ASC")
    private List<ShipmentHistory> history = new ArrayList<>();

    protected Shipment() {
    }

    public Shipment(Long clientId, String clientName, String clientEmail, boolean clientVerified, City originCity,
                    City destinationCity, double weightKg, String description, ServiceLevel serviceLevel, Instant plannedDeliveryAt) {
        if (originCity == destinationCity) {
            throw new BusinessRuleException("La ville de départ et la ville d'arrivée doivent être différentes");
        }
        this.clientId = clientId;
        this.clientName = clientName;
        this.clientEmail = clientEmail;
        this.clientVerified = clientVerified;
        this.originCity = originCity;
        this.destinationCity = destinationCity;
        this.distanceKm = originCity.roadDistanceTo(destinationCity);
        this.weightKg = weightKg;
        this.description = description;
        this.serviceLevel = serviceLevel;
        this.plannedDeliveryAt = plannedDeliveryAt;
    }

    @PrePersist
    void onCreate() {
        createdAt = updatedAt = Instant.now();
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }

    public void price(BigDecimal ht, BigDecimal ttc, String source) {
        this.priceHt = ht;
        this.priceTtc = ttc;
        this.pricingSource = source;
    }

    public void assignTrackingNumber() {
        this.trackingNumber = "SL-%d-%06d".formatted(java.time.Year.now().getValue(), id);
    }

    public void assign(Long vehicleId, Long driverId, String by) {
        if (status != ShipmentStatus.CREATED && status != ShipmentStatus.ASSIGNED) {
            throw new BusinessRuleException("Seule une expédition créée (ou déjà affectée) peut être (ré)affectée");
        }
        this.vehicleId = vehicleId;
        this.driverId = driverId;
        moveTo(ShipmentStatus.ASSIGNED, by, "Véhicule " + vehicleId + ", chauffeur " + driverId, true);
    }

    /** Change le statut en respectant la machine à états. */
    public void changeStatus(ShipmentStatus target, String by, String comment) {
        moveTo(target, by, comment, false);
        if (target == ShipmentStatus.DELIVERED) {
            this.deliveredAt = Instant.now();
            this.delayed = deliveredAt.isAfter(plannedDeliveryAt);
        }
    }

    private void moveTo(ShipmentStatus target, String by, String comment, boolean allowSame) {
        boolean same = allowSame && status == target;
        if (!same && !TRANSITIONS.get(status).contains(target)) {
            throw new BusinessRuleException("Transition interdite : " + status + " → " + target);
        }
        this.status = target;
        history.add(new ShipmentHistory(this, target, by, comment));
    }

    public void markDelayRisk(String comment) {
        if (!delayed) {
            this.delayed = true;
            history.add(new ShipmentHistory(this, status, "tracking-service", comment));
        }
    }

    public void recordCreation(String by) {
        history.add(new ShipmentHistory(this, ShipmentStatus.CREATED, by, "Expédition créée"));
    }

    public static boolean canMove(ShipmentStatus from, ShipmentStatus to) {
        return TRANSITIONS.get(from).contains(to);
    }

    public Long getId() { return id; }
    public String getTrackingNumber() { return trackingNumber; }
    public Long getClientId() { return clientId; }
    public String getClientName() { return clientName; }
    public String getClientEmail() { return clientEmail; }
    public boolean isClientVerified() { return clientVerified; }
    public City getOriginCity() { return originCity; }
    public City getDestinationCity() { return destinationCity; }
    public double getDistanceKm() { return distanceKm; }
    public double getWeightKg() { return weightKg; }
    public String getDescription() { return description; }
    public ServiceLevel getServiceLevel() { return serviceLevel; }
    public ShipmentStatus getStatus() { return status; }
    public Long getVehicleId() { return vehicleId; }
    public Long getDriverId() { return driverId; }
    public BigDecimal getPriceHt() { return priceHt; }
    public BigDecimal getPriceTtc() { return priceTtc; }
    public String getPricingSource() { return pricingSource; }
    public Instant getPlannedDeliveryAt() { return plannedDeliveryAt; }
    public Instant getDeliveredAt() { return deliveredAt; }
    public boolean isDelayed() { return delayed; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public List<ShipmentHistory> getHistory() { return history; }
}
