package ma.emsi.smartlogistics.tracking;

import ma.emsi.smartlogistics.events.PositionEvent;
import ma.emsi.smartlogistics.events.ShipmentEvent;
import ma.emsi.smartlogistics.events.ShipmentStatus;
import ma.emsi.smartlogistics.tracking.streams.EtaCalculator;
import ma.emsi.smartlogistics.tracking.streams.LiveStatus;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class EtaCalculatorTest {

    static final Instant NOW = Instant.parse("2026-12-03T10:00:00Z");

    static ShipmentEvent shipment(ShipmentStatus status, Instant planned) {
        // Tanger → Casablanca
        return new ShipmentEvent("e", ShipmentEvent.STATUS_CHANGED, 1L, "SL-2026-000001", 1L, "Atlas", "a@example.com", status,
                3L, 2L, "Tanger", 35.7595, -5.8340, "Casablanca", 33.5731, -7.5898, 250, "STANDARD", null, planned, null,
                false, NOW);
    }

    @Test
    void etaFromRemainingDistanceAndSpeed() {
        // Position à Rabat (≈ 87 km de Casablanca à vol d'oiseau, ≈ 109 km par la route), 80 km/h → ≈ 1 h 22
        LiveStatus s = EtaCalculator.compute(new PositionEvent(3L, 1L, 34.0209, -6.8416, 80, NOW),
                shipment(ShipmentStatus.IN_TRANSIT, NOW.plus(Duration.ofHours(3))));
        assertThat(s.remainingKm()).isBetween(100.0, 120.0);
        assertThat(Duration.between(NOW, s.estimatedArrival()).toMinutes()).isBetween(75L, 90L);
        assertThat(s.delayRisk()).isFalse();
        assertThat(s.delayMinutes()).isZero();
    }

    @Test
    void lateEtaRaisesDelayRisk() {
        LiveStatus s = EtaCalculator.compute(new PositionEvent(3L, 1L, 34.0209, -6.8416, 80, NOW),
                shipment(ShipmentStatus.IN_TRANSIT, NOW.plus(Duration.ofMinutes(30))));
        assertThat(s.delayRisk()).isTrue();
        assertThat(s.delayMinutes()).isGreaterThan(40);
    }

    @Test
    void stoppedVehicleUsesTheMinimumSpeed() {
        LiveStatus s = EtaCalculator.compute(new PositionEvent(3L, 1L, 34.0209, -6.8416, 0, NOW),
                shipment(ShipmentStatus.IN_TRANSIT, NOW.plus(Duration.ofHours(10))));
        assertThat(Duration.between(NOW, s.estimatedArrival()).toHours()).isBetween(5L, 6L); // ≈ 109 km à 20 km/h
    }

    @Test
    void noAlertWhenTheShipmentIsNotOnTheRoad() {
        LiveStatus s = EtaCalculator.compute(new PositionEvent(3L, 1L, 34.0209, -6.8416, 80, NOW),
                shipment(ShipmentStatus.DELIVERED, NOW.minus(Duration.ofHours(1))));
        assertThat(s.delayRisk()).isFalse();
    }
}
