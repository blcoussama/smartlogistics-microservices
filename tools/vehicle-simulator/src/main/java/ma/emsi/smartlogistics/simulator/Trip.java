package ma.emsi.smartlogistics.simulator;

import java.time.Instant;

/** Trajet simulé d'un véhicule : progression en ligne droite (coordonnées interpolées) à vitesse réglable. */
public class Trip {

    static final double ROAD_FACTOR = 1.25;

    private final Long shipmentId;
    private final String trackingNumber;
    private final Long vehicleId;
    private final String route;
    private final double originLat;
    private final double originLng;
    private final double destinationLat;
    private final double destinationLng;
    private final double totalKm;
    private volatile double speedKmh;
    private double travelledKm;
    private volatile boolean paused;
    private Instant lastPublished;

    public Trip(Long shipmentId, String trackingNumber, Long vehicleId, String route, double originLat, double originLng,
                double destinationLat, double destinationLng, double speedKmh) {
        this.shipmentId = shipmentId;
        this.trackingNumber = trackingNumber;
        this.vehicleId = vehicleId;
        this.route = route;
        this.originLat = originLat;
        this.originLng = originLng;
        this.destinationLat = destinationLat;
        this.destinationLng = destinationLng;
        this.totalKm = haversine(originLat, originLng, destinationLat, destinationLng) * ROAD_FACTOR;
        this.speedKmh = speedKmh;
    }

    /** Avance pendant {@code simulatedSeconds} de temps simulé. */
    public synchronized void advance(double simulatedSeconds) {
        if (!paused && !arrived()) {
            travelledKm = Math.min(totalKm, travelledKm + speedKmh * simulatedSeconds / 3600.0);
        }
    }

    public synchronized double progress() {
        return totalKm == 0 ? 1 : travelledKm / totalKm;
    }

    public synchronized double lat() {
        return originLat + (destinationLat - originLat) * progress();
    }

    public synchronized double lng() {
        return originLng + (destinationLng - originLng) * progress();
    }

    public boolean arrived() {
        return progress() >= 1.0;
    }

    public double reportedSpeed() {
        return paused || arrived() ? 0 : speedKmh;
    }

    static double haversine(double lat1, double lon1, double lat2, double lon2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return 6371.0 * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }

    public void setSpeedKmh(double speedKmh) { this.speedKmh = speedKmh; }
    public void setPaused(boolean paused) { this.paused = paused; }
    public void setLastPublished(Instant at) { this.lastPublished = at; }
    public Long getShipmentId() { return shipmentId; }
    public String getTrackingNumber() { return trackingNumber; }
    public Long getVehicleId() { return vehicleId; }
    public String getRoute() { return route; }
    public double getTotalKm() { return totalKm; }
    public synchronized double getTravelledKm() { return travelledKm; }
    public double getSpeedKmh() { return speedKmh; }
    public boolean isPaused() { return paused; }
    public Instant getLastPublished() { return lastPublished; }
}
