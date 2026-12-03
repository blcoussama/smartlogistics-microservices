package ma.emsi.smartlogistics.simulator;

import ma.emsi.smartlogistics.events.ShipmentEvent;
import ma.emsi.smartlogistics.events.ShipmentStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/** Trajets en cours, tenus à jour à partir des événements d'expédition (Kafka). */
@Component
public class TripRegistry {

    private static final Logger log = LoggerFactory.getLogger(TripRegistry.class);

    private final Map<Long, Trip> trips = new ConcurrentHashMap<>();
    private final double cruiseSpeed;

    public TripRegistry(@Value("${app.simulator.cruise-speed-kmh:80}") double cruiseSpeed) {
        this.cruiseSpeed = cruiseSpeed;
    }

    public void on(ShipmentEvent e) {
        if (e.status() == ShipmentStatus.IN_TRANSIT && e.vehicleId() != null) {
            trips.computeIfAbsent(e.shipmentId(), id -> {
                double speed = cruiseSpeed + ThreadLocalRandom.current().nextDouble(-8, 8);
                log.info("Départ simulé : {} (véhicule {}) {} → {}", e.trackingNumber(), e.vehicleId(), e.originCity(), e.destinationCity());
                return new Trip(e.shipmentId(), e.trackingNumber(), e.vehicleId(), e.originCity() + " → " + e.destinationCity(),
                        e.originLat(), e.originLng(), e.destinationLat(), e.destinationLng(), Math.round(speed * 10) / 10.0);
            });
        } else if (e.status() == ShipmentStatus.DELIVERED || e.status() == ShipmentStatus.CANCELLED) {
            if (trips.remove(e.shipmentId()) != null) {
                log.info("Fin du trajet simulé : {}", e.trackingNumber());
            }
        }
    }

    public Collection<Trip> all() {
        return trips.values();
    }

    public Optional<Trip> get(Long shipmentId) {
        return Optional.ofNullable(trips.get(shipmentId));
    }
}
