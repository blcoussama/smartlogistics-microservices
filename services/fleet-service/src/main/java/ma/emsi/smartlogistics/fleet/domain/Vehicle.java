package ma.emsi.smartlogistics.fleet.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;

/** Véhicule de la flotte. */
@Entity
@Table(name = "vehicles")
public class Vehicle {

    public enum Type { VAN, TRUCK, SEMI_TRAILER }

    public enum Status { AVAILABLE, ON_MISSION, MAINTENANCE }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "plate_number", nullable = false, unique = true, length = 20)
    private String plateNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Type type;

    @Column(nullable = false, length = 60)
    private String model;

    @Column(name = "capacity_kg", nullable = false)
    private double capacityKg;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Status status = Status.AVAILABLE;

    @Column(name = "current_shipment_id")
    private Long currentShipmentId;

    @Column(name = "home_city", nullable = false, length = 60)
    private String homeCity;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Vehicle() {
    }

    public Vehicle(String plateNumber, Type type, String model, double capacityKg, String homeCity) {
        this.plateNumber = plateNumber;
        this.type = type;
        this.model = model;
        this.capacityKg = capacityKg;
        this.homeCity = homeCity;
    }

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
    }

    public void update(Type type, String model, double capacityKg, String homeCity) {
        this.type = type;
        this.model = model;
        this.capacityKg = capacityKg;
        this.homeCity = homeCity;
    }

    public void startMission(Long shipmentId) {
        this.status = Status.ON_MISSION;
        this.currentShipmentId = shipmentId;
    }

    public void endMission(Long shipmentId) {
        if (currentShipmentId == null || currentShipmentId.equals(shipmentId)) {
            this.status = Status.AVAILABLE;
            this.currentShipmentId = null;
        }
    }

    public Long getId() { return id; }
    public String getPlateNumber() { return plateNumber; }
    public Type getType() { return type; }
    public String getModel() { return model; }
    public double getCapacityKg() { return capacityKg; }
    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }
    public Long getCurrentShipmentId() { return currentShipmentId; }
    public String getHomeCity() { return homeCity; }
    public Instant getCreatedAt() { return createdAt; }
}
