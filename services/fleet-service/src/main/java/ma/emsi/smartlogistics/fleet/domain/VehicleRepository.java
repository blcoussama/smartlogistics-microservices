package ma.emsi.smartlogistics.fleet.domain;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface VehicleRepository extends JpaRepository<Vehicle, Long> {
    List<Vehicle> findByStatusOrderByPlateNumber(Vehicle.Status status);

    List<Vehicle> findAllByOrderByPlateNumber();

    boolean existsByPlateNumberIgnoreCase(String plate);

    long countByStatus(Vehicle.Status status);

    Optional<Vehicle> findByCurrentShipmentId(Long shipmentId);
}
