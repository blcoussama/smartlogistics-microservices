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

/** Chauffeur. */
@Entity
@Table(name = "drivers")
public class Driver {

    public enum Status { AVAILABLE, ON_MISSION, OFF_DUTY }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "first_name", nullable = false, length = 60)
    private String firstName;

    @Column(name = "last_name", nullable = false, length = 60)
    private String lastName;

    @Column(name = "license_number", nullable = false, unique = true, length = 30)
    private String licenseNumber;

    @Column(length = 30)
    private String phone;

    @Column(length = 120)
    private String email;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Status status = Status.AVAILABLE;

    @Column(name = "current_shipment_id")
    private Long currentShipmentId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Driver() {
    }

    public Driver(String firstName, String lastName, String licenseNumber, String phone, String email) {
        this.firstName = firstName;
        this.lastName = lastName;
        this.licenseNumber = licenseNumber;
        this.phone = phone;
        this.email = email;
    }

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
    }

    public void update(String firstName, String lastName, String phone, String email) {
        this.firstName = firstName;
        this.lastName = lastName;
        this.phone = phone;
        this.email = email;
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

    public String fullName() {
        return firstName + " " + lastName;
    }

    public Long getId() { return id; }
    public String getFirstName() { return firstName; }
    public String getLastName() { return lastName; }
    public String getLicenseNumber() { return licenseNumber; }
    public String getPhone() { return phone; }
    public String getEmail() { return email; }
    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }
    public Long getCurrentShipmentId() { return currentShipmentId; }
    public Instant getCreatedAt() { return createdAt; }
}
