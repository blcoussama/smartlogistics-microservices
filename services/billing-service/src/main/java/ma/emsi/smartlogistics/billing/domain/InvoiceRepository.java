package ma.emsi.smartlogistics.billing.domain;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.math.BigDecimal;
import java.util.List;

public interface InvoiceRepository extends JpaRepository<Invoice, Long> {

    boolean existsByShipmentId(Long shipmentId);

    Page<Invoice> findByClientId(Long clientId, Pageable pageable);

    Page<Invoice> findByStatus(Invoice.Status status, Pageable pageable);

    Page<Invoice> findByClientIdAndStatus(Long clientId, Invoice.Status status, Pageable pageable);

    long countByStatus(Invoice.Status status);

    @Query("select coalesce(sum(i.amountTtc), 0) from Invoice i where i.status = :status")
    BigDecimal totalByStatus(Invoice.Status status);

    /** Chiffre d'affaires TTC par mois d'émission (aaaa-mm). */
    @Query(value = "select to_char(issued_at at time zone 'Africa/Casablanca', 'YYYY-MM') as month, sum(amount_ttc) as total "
            + "from invoices group by 1 order by 1", nativeQuery = true)
    List<Object[]> revenueByMonth();
}
