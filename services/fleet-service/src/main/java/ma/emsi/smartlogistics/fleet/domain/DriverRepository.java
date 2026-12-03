package ma.emsi.smartlogistics.fleet.domain;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface DriverRepository extends JpaRepository<Driver, Long> {
    List<Driver> findByStatusOrderByLastName(Driver.Status status);

    List<Driver> findAllByOrderByLastName();

    boolean existsByLicenseNumberIgnoreCase(String license);

    long countByStatus(Driver.Status status);

    Optional<Driver> findByCurrentShipmentId(Long shipmentId);
}
