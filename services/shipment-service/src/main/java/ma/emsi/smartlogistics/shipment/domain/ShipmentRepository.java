package ma.emsi.smartlogistics.shipment.domain;

import ma.emsi.smartlogistics.events.ShipmentStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface ShipmentRepository extends JpaRepository<Shipment, Long>, JpaSpecificationExecutor<Shipment> {

    Optional<Shipment> findByTrackingNumber(String trackingNumber);

    Page<Shipment> findByClientId(Long clientId, Pageable pageable);

    Page<Shipment> findByDriverId(Long driverId, Pageable pageable);

    long countByStatus(ShipmentStatus status);

    long countByDelayedTrue();

    @Query("select coalesce(sum(s.priceTtc), 0) from Shipment s where s.status = ma.emsi.smartlogistics.events.ShipmentStatus.DELIVERED")
    BigDecimal deliveredRevenue();

    @Query("select s.createdAt from Shipment s where s.createdAt >= :since")
    List<Instant> createdSince(Instant since);
}
