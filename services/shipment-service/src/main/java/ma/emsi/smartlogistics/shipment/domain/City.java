package ma.emsi.smartlogistics.shipment.domain;

import java.util.Arrays;
import java.util.Optional;

/** Villes desservies, avec leurs coordonnées (pour la distance, la carte et la simulation GPS). */
public enum City {
    TANGER("Tanger", 35.7595, -5.8340),
    TETOUAN("Tétouan", 35.5785, -5.3684),
    RABAT("Rabat", 34.0209, -6.8416),
    KENITRA("Kénitra", 34.2610, -6.5802),
    CASABLANCA("Casablanca", 33.5731, -7.5898),
    FES("Fès", 34.0181, -5.0078),
    MEKNES("Meknès", 33.8935, -5.5473),
    MARRAKECH("Marrakech", 31.6295, -7.9811),
    AGADIR("Agadir", 30.4278, -9.5981),
    OUJDA("Oujda", 34.6814, -1.9086),
    EL_JADIDA("El Jadida", 33.2316, -8.5007),
    NADOR("Nador", 35.1681, -2.9335);

    private static final double EARTH_RADIUS_KM = 6371.0;
    /** Coefficient route / vol d'oiseau. */
    private static final double ROAD_FACTOR = 1.25;

    private final String label;
    private final double lat;
    private final double lng;

    City(String label, double lat, double lng) {
        this.label = label;
        this.lat = lat;
        this.lng = lng;
    }

    public String label() { return label; }
    public double lat() { return lat; }
    public double lng() { return lng; }

    public static Optional<City> of(String value) {
        if (value == null) {
            return Optional.empty();
        }
        return Arrays.stream(values()).filter(c -> c.name().equalsIgnoreCase(value) || c.label.equalsIgnoreCase(value)).findFirst();
    }

    /** Distance routière estimée (formule de haversine × coefficient routier), en km. */
    public double roadDistanceTo(City other) {
        return Math.round(haversine(lat, lng, other.lat, other.lng) * ROAD_FACTOR * 10) / 10.0;
    }

    public static double haversine(double lat1, double lon1, double lat2, double lon2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return EARTH_RADIUS_KM * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }
}
