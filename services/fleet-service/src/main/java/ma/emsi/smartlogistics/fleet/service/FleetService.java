package ma.emsi.smartlogistics.fleet.service;

import ma.emsi.smartlogistics.fleet.domain.Driver;
import ma.emsi.smartlogistics.fleet.domain.DriverRepository;
import ma.emsi.smartlogistics.fleet.domain.Vehicle;
import ma.emsi.smartlogistics.fleet.domain.VehicleRepository;
import ma.emsi.smartlogistics.fleet.web.FleetDtos.DriverRequest;
import ma.emsi.smartlogistics.fleet.web.FleetDtos.DriverResponse;
import ma.emsi.smartlogistics.fleet.web.FleetDtos.FleetStats;
import ma.emsi.smartlogistics.fleet.web.FleetDtos.VehicleRequest;
import ma.emsi.smartlogistics.fleet.web.FleetDtos.VehicleResponse;
import ma.emsi.smartlogistics.starter.BusinessRuleException;
import ma.emsi.smartlogistics.starter.ResourceNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Règles de la flotte : unicité des immatriculations et permis, missions, maintenance. */
@Service
@Transactional
public class FleetService {

    private static final Logger log = LoggerFactory.getLogger(FleetService.class);

    private final VehicleRepository vehicles;
    private final DriverRepository drivers;

    public FleetService(VehicleRepository vehicles, DriverRepository drivers) {
        this.vehicles = vehicles;
        this.drivers = drivers;
    }

    // ---------------- véhicules

    @Transactional(readOnly = true)
    public List<VehicleResponse> vehicles(Vehicle.Status status) {
        return (status == null ? vehicles.findAllByOrderByPlateNumber() : vehicles.findByStatusOrderByPlateNumber(status))
                .stream().map(VehicleResponse::of).toList();
    }

    @Transactional(readOnly = true)
    public VehicleResponse vehicle(Long id) {
        return VehicleResponse.of(findVehicle(id));
    }

    public VehicleResponse createVehicle(VehicleRequest r) {
        if (vehicles.existsByPlateNumberIgnoreCase(r.plateNumber())) {
            throw new BusinessRuleException("L'immatriculation " + r.plateNumber() + " existe déjà");
        }
        return VehicleResponse.of(vehicles.save(new Vehicle(r.plateNumber(), r.type(), r.model(), r.capacityKg(), r.homeCity())));
    }

    public VehicleResponse updateVehicle(Long id, VehicleRequest r) {
        Vehicle v = findVehicle(id);
        v.update(r.type(), r.model(), r.capacityKg(), r.homeCity());
        return VehicleResponse.of(v);
    }

    public VehicleResponse setVehicleStatus(Long id, Vehicle.Status status) {
        Vehicle v = findVehicle(id);
        if (v.getStatus() == Vehicle.Status.ON_MISSION && status != Vehicle.Status.ON_MISSION) {
            throw new BusinessRuleException("Le véhicule " + v.getPlateNumber() + " est en mission : terminez la livraison d'abord");
        }
        if (status == Vehicle.Status.ON_MISSION) {
            throw new BusinessRuleException("Une mission commence uniquement par l'affectation d'une expédition");
        }
        v.setStatus(status);
        return VehicleResponse.of(v);
    }

    // ---------------- chauffeurs

    @Transactional(readOnly = true)
    public List<DriverResponse> drivers(Driver.Status status) {
        return (status == null ? drivers.findAllByOrderByLastName() : drivers.findByStatusOrderByLastName(status))
                .stream().map(DriverResponse::of).toList();
    }

    @Transactional(readOnly = true)
    public DriverResponse driver(Long id) {
        return DriverResponse.of(findDriver(id));
    }

    public DriverResponse createDriver(DriverRequest r) {
        if (drivers.existsByLicenseNumberIgnoreCase(r.licenseNumber())) {
            throw new BusinessRuleException("Le permis " + r.licenseNumber() + " est déjà enregistré");
        }
        return DriverResponse.of(drivers.save(new Driver(r.firstName(), r.lastName(), r.licenseNumber(), r.phone(), r.email())));
    }

    public DriverResponse updateDriver(Long id, DriverRequest r) {
        Driver d = findDriver(id);
        d.update(r.firstName(), r.lastName(), r.phone(), r.email());
        return DriverResponse.of(d);
    }

    public DriverResponse setDriverStatus(Long id, Driver.Status status) {
        Driver d = findDriver(id);
        if (d.getStatus() == Driver.Status.ON_MISSION || status == Driver.Status.ON_MISSION) {
            throw new BusinessRuleException("Le statut « en mission » est géré par les affectations d'expéditions");
        }
        d.setStatus(status);
        return DriverResponse.of(d);
    }

    // ---------------- missions (appelées par le consommateur Kafka)

    public void startMission(Long shipmentId, Long vehicleId, Long driverId) {
        if (vehicleId != null) {
            vehicles.findById(vehicleId).ifPresent(v -> v.startMission(shipmentId));
        }
        if (driverId != null) {
            drivers.findById(driverId).ifPresent(d -> d.startMission(shipmentId));
        }
        log.info("Mission démarrée : expédition {} → véhicule {}, chauffeur {}", shipmentId, vehicleId, driverId);
    }

    public void endMission(Long shipmentId) {
        vehicles.findByCurrentShipmentId(shipmentId).ifPresent(v -> v.endMission(shipmentId));
        drivers.findByCurrentShipmentId(shipmentId).ifPresent(d -> d.endMission(shipmentId));
        log.info("Mission terminée : expédition {} — véhicule et chauffeur libérés", shipmentId);
    }

    @Transactional(readOnly = true)
    public FleetStats stats() {
        Map<String, Long> v = new LinkedHashMap<>();
        Arrays.stream(Vehicle.Status.values()).forEach(s -> v.put(s.name(), vehicles.countByStatus(s)));
        Map<String, Long> d = new LinkedHashMap<>();
        Arrays.stream(Driver.Status.values()).forEach(s -> d.put(s.name(), drivers.countByStatus(s)));
        return new FleetStats(v, d);
    }

    private Vehicle findVehicle(Long id) {
        return vehicles.findById(id).orElseThrow(() -> new ResourceNotFoundException("Véhicule", id));
    }

    private Driver findDriver(Long id) {
        return drivers.findById(id).orElseThrow(() -> new ResourceNotFoundException("Chauffeur", id));
    }
}
