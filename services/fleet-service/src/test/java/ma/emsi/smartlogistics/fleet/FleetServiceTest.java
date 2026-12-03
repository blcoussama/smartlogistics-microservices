package ma.emsi.smartlogistics.fleet;

import ma.emsi.smartlogistics.fleet.domain.DriverRepository;
import ma.emsi.smartlogistics.fleet.domain.Vehicle;
import ma.emsi.smartlogistics.fleet.domain.VehicleRepository;
import ma.emsi.smartlogistics.fleet.service.FleetService;
import ma.emsi.smartlogistics.starter.BusinessRuleException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FleetServiceTest {

    @Mock
    VehicleRepository vehicles;
    @Mock
    DriverRepository drivers;
    @InjectMocks
    FleetService service;

    @Test
    void vehicleOnMissionCannotGoToMaintenance() {
        Vehicle v = new Vehicle("12345-A-1", Vehicle.Type.VAN, "Master", 1500, "Tanger");
        v.startMission(7L);
        when(vehicles.findById(1L)).thenReturn(Optional.of(v));

        assertThatThrownBy(() -> service.setVehicleStatus(1L, Vehicle.Status.MAINTENANCE))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("en mission");
    }

    @Test
    void missionStatusCannotBeSetByHand() {
        Vehicle v = new Vehicle("12345-A-1", Vehicle.Type.VAN, "Master", 1500, "Tanger");
        when(vehicles.findById(1L)).thenReturn(Optional.of(v));

        assertThatThrownBy(() -> service.setVehicleStatus(1L, Vehicle.Status.ON_MISSION)).isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void endMissionOnlyFreesTheVehicleOfThatShipment() {
        Vehicle v = new Vehicle("12345-A-1", Vehicle.Type.VAN, "Master", 1500, "Tanger");
        v.startMission(7L);
        v.endMission(8L);
        assertThat(v.getStatus()).isEqualTo(Vehicle.Status.ON_MISSION);
        v.endMission(7L);
        assertThat(v.getStatus()).isEqualTo(Vehicle.Status.AVAILABLE);
        assertThat(v.getCurrentShipmentId()).isNull();
    }
}
