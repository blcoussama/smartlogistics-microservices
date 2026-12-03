package ma.emsi.smartlogistics.notification.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import ma.emsi.smartlogistics.notification.service.NotificationService;
import ma.emsi.smartlogistics.notification.web.NotificationDtos.NotificationResponse;
import ma.emsi.smartlogistics.notification.web.NotificationDtos.NotificationStats;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/notifications")
@Tag(name = "Notifications", description = "Journal des e-mails envoyés (RabbitMQ / Kafka → SMTP)")
public class NotificationController {

    private final NotificationService service;

    public NotificationController(NotificationService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Notifications (un client ne voit que celles reçues à son adresse)")
    public Page<NotificationResponse> list(@RequestParam(required = false) String trackingNumber,
                                           @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return service.list(trackingNumber, PageRequest.of(page, Math.min(size, 100), Sort.by(Sort.Direction.DESC, "createdAt")));
    }

    @GetMapping("/stats")
    @PreAuthorize("hasAnyRole('ADMIN','DISPATCHER')")
    public NotificationStats stats() {
        return service.stats();
    }
}
