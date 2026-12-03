package ma.emsi.smartlogistics.shipment;

import ma.emsi.smartlogistics.events.ShipmentStatus;
import ma.emsi.smartlogistics.shipment.domain.City;
import ma.emsi.smartlogistics.shipment.domain.Shipment;
import ma.emsi.smartlogistics.starter.BusinessRuleException;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Tests unitaires du domaine : distance, machine à états, retard constaté à la livraison. */
class ShipmentDomainTest {

    private Shipment shipment(Instant planned) {
        return new Shipment(1L, "Atlas", "a@example.com", true, City.TANGER, City.CASABLANCA, 300, "Tissus",
                Shipment.ServiceLevel.STANDARD, planned);
    }

    @Test
    void roadDistanceTangerCasablancaIsRealistic() {
        assertThat(City.TANGER.roadDistanceTo(City.CASABLANCA)).isBetween(330.0, 380.0);
        assertThat(City.of("Fès")).contains(City.FES);
        assertThat(City.of("casablanca")).contains(City.CASABLANCA);
    }

    @Test
    void sameOriginAndDestinationIsRejected() {
        assertThatThrownBy(() -> new Shipment(1L, "Atlas", null, true, City.FES, City.FES, 10, null,
                Shipment.ServiceLevel.STANDARD, Instant.now())).isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void lifecycleFollowsTheStateMachine() {
        Shipment s = shipment(Instant.now().plusSeconds(3600));
        s.assign(3L, 2L, "dispatcher");
        s.changeStatus(ShipmentStatus.PICKED_UP, "driver", null);
        s.changeStatus(ShipmentStatus.IN_TRANSIT, "driver", null);
        s.changeStatus(ShipmentStatus.DELIVERED, "driver", null);

        assertThat(s.getStatus()).isEqualTo(ShipmentStatus.DELIVERED);
        assertThat(s.getDeliveredAt()).isNotNull();
        assertThat(s.isDelayed()).isFalse();
        assertThat(s.getHistory()).hasSize(4);
    }

    @Test
    void cannotSkipSteps() {
        Shipment s = shipment(Instant.now().plusSeconds(3600));
        assertThatThrownBy(() -> s.changeStatus(ShipmentStatus.DELIVERED, "x", null))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("CREATED → DELIVERED");
        assertThat(Shipment.canMove(ShipmentStatus.IN_TRANSIT, ShipmentStatus.CANCELLED)).isFalse();
    }

    @Test
    void lateDeliveryIsFlaggedAsDelayed() {
        Shipment s = shipment(Instant.now().minusSeconds(60));
        s.assign(3L, 2L, "d");
        s.changeStatus(ShipmentStatus.PICKED_UP, "d", null);
        s.changeStatus(ShipmentStatus.IN_TRANSIT, "d", null);
        s.changeStatus(ShipmentStatus.DELIVERED, "d", null);
        assertThat(s.isDelayed()).isTrue();
    }
}
