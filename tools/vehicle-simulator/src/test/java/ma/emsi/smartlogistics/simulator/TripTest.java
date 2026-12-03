package ma.emsi.smartlogistics.simulator;

import ma.emsi.smartlogistics.events.ShipmentEvent;
import ma.emsi.smartlogistics.events.ShipmentStatus;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class TripTest {

    @Test
    void vehicleMovesTowardsTheDestinationThenStops() {
        Trip t = new Trip(1L, "SL-1", 3L, "Tanger → Tétouan", 35.7595, -5.8340, 35.5785, -5.3684, 60);
        assertThat(t.getTotalKm()).isBetween(50.0, 70.0);
        t.advance(1800); // 30 min à 60 km/h = 30 km
        assertThat(t.getTravelledKm()).isEqualTo(30.0);
        assertThat(t.lat()).isBetween(35.5785, 35.7595);
        t.setPaused(true);
        t.advance(3600);
        assertThat(t.getTravelledKm()).isEqualTo(30.0);
        assertThat(t.reportedSpeed()).isZero();
        t.setPaused(false);
        t.advance(7200);
        assertThat(t.arrived()).isTrue();
        assertThat(t.lat()).isEqualTo(35.5785);
        assertThat(t.reportedSpeed()).isZero();
    }

    @Test
    void registryFollowsShipmentEvents() {
        TripRegistry registry = new TripRegistry(80);
        registry.on(event(ShipmentStatus.ASSIGNED));
        assertThat(registry.all()).isEmpty();
        registry.on(event(ShipmentStatus.IN_TRANSIT));
        assertThat(registry.get(9L)).isPresent();
        registry.on(event(ShipmentStatus.DELIVERED));
        assertThat(registry.all()).isEmpty();
    }

    private static ShipmentEvent event(ShipmentStatus status) {
        return new ShipmentEvent("e", ShipmentEvent.STATUS_CHANGED, 9L, "SL-9", 1L, "X", null, status, 3L, 2L, "Fès", 34.0181,
                -5.0078, "Meknès", 33.8935, -5.5473, 10, "STANDARD", null, Instant.now(), null, false, Instant.now());
    }
}
