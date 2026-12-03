package ma.emsi.smartlogistics.shipment.domain;

import ma.emsi.smartlogistics.events.ShipmentStatus;
import org.springframework.data.jpa.domain.Specification;

import java.time.Instant;

/** Critères de recherche composables (utilisés par la liste REST et par GraphQL). */
public final class ShipmentSpecifications {

    private ShipmentSpecifications() {
    }

    public static Specification<Shipment> withStatus(ShipmentStatus status) {
        return (root, q, cb) -> status == null ? null : cb.equal(root.get("status"), status);
    }

    public static Specification<Shipment> forClient(Long clientId) {
        return (root, q, cb) -> clientId == null ? null : cb.equal(root.get("clientId"), clientId);
    }

    public static Specification<Shipment> forDriver(Long driverId) {
        return (root, q, cb) -> driverId == null ? null : cb.equal(root.get("driverId"), driverId);
    }

    public static Specification<Shipment> fromCity(City city) {
        return (root, q, cb) -> city == null ? null : cb.equal(root.get("originCity"), city);
    }

    public static Specification<Shipment> toCity(City city) {
        return (root, q, cb) -> city == null ? null : cb.equal(root.get("destinationCity"), city);
    }

    public static Specification<Shipment> delayed(Boolean delayed) {
        return (root, q, cb) -> delayed == null ? null : cb.equal(root.get("delayed"), delayed);
    }

    public static Specification<Shipment> createdBetween(Instant from, Instant to) {
        return (root, q, cb) -> {
            if (from == null && to == null) {
                return null;
            }
            if (from == null) {
                return cb.lessThan(root.get("createdAt"), to);
            }
            if (to == null) {
                return cb.greaterThanOrEqualTo(root.get("createdAt"), from);
            }
            return cb.between(root.get("createdAt"), from, to);
        };
    }

    public static Specification<Shipment> trackingContains(String text) {
        return (root, q, cb) -> text == null || text.isBlank() ? null
                : cb.like(cb.lower(root.get("trackingNumber")), "%" + text.trim().toLowerCase() + "%");
    }
}
