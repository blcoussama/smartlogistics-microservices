package ma.emsi.smartlogistics.notification.domain;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    boolean existsByMessageId(String messageId);

    Page<Notification> findByRecipientIgnoreCase(String recipient, Pageable pageable);

    Page<Notification> findByTrackingNumber(String trackingNumber, Pageable pageable);

    long countByStatus(Notification.Status status);

    @Query("select n.category, count(n) from Notification n group by n.category order by n.category")
    List<Object[]> countByCategory();
}
