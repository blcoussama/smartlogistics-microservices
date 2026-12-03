package ma.emsi.smartlogistics.tracking.streams;

import ma.emsi.smartlogistics.events.PositionEvent;
import ma.emsi.smartlogistics.events.ShipmentEvent;
import ma.emsi.smartlogistics.events.ShipmentStatus;

import java.time.Duration;
import java.time.Instant;

/** Estimation de l'heure d'arrivée et du risque de retard (fonction pure, testée seule). */
public final class EtaCalculator {

    /** Coefficient route / vol d'oiseau (le même que pour la distance des devis). */
    static final double ROAD_FACTOR = 1.25;
    /** Vitesse plancher : un véhicule arrêté n'a pas une ETA infinie (pause, feu, bouchon). */
    static final double MIN_SPEED_KMH = 20.0;
    /** Tolérance avant de déclarer un risque de retard. */
    public static final long DELAY_THRESHOLD_MINUTES = 15;

    private EtaCalculator() {
    }

    public static LiveStatus compute(PositionEvent p, ShipmentEvent s) {
        double remaining = Math.round(haversine(p.lat(), p.lng(), s.destinationLat(), s.destinationLng()) * ROAD_FACTOR * 10) / 10.0;
        double speed = Math.max(p.speedKmh(), MIN_SPEED_KMH);
        Instant eta = p.timestamp().plus(Duration.ofSeconds(Math.round(remaining / speed * 3600)));
        long delay = s.plannedDeliveryAt() == null ? 0 : Math.max(0, Duration.between(s.plannedDeliveryAt(), eta).toMinutes());
        boolean active = s.status() == ShipmentStatus.PICKED_UP || s.status() == ShipmentStatus.IN_TRANSIT;
        return new LiveStatus(s.shipmentId(), s.trackingNumber(), p.vehicleId(), s.clientId(), s.clientEmail(), s.driverId(), s.status(),
                s.originCity(), s.destinationCity(), s.destinationLat(), s.destinationLng(), p.lat(), p.lng(), p.speedKmh(),
                remaining, eta, s.plannedDeliveryAt(), delay, active && delay > DELAY_THRESHOLD_MINUTES, p.timestamp());
    }

    static double haversine(double lat1, double lon1, double lat2, double lon2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return 6371.0 * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }
}
