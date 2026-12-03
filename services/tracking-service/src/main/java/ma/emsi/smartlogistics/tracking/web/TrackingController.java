package ma.emsi.smartlogistics.tracking.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import ma.emsi.smartlogistics.starter.ResourceNotFoundException;
import ma.emsi.smartlogistics.tracking.live.LiveView;
import ma.emsi.smartlogistics.tracking.live.PositionDocument;
import ma.emsi.smartlogistics.tracking.live.TrackingQueryService;
import ma.emsi.smartlogistics.tracking.streams.LiveStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/tracking")
@Tag(name = "Suivi temps réel", description = "Positions, ETA et retards (Kafka Streams + MongoDB) ; flux live sur /ws (STOMP)")
public class TrackingController {

    private final TrackingQueryService tracking;

    public TrackingController(TrackingQueryService tracking) {
        this.tracking = tracking;
    }

    @GetMapping("/live")
    @PreAuthorize("hasAnyRole('ADMIN','DISPATCHER')")
    @Operation(summary = "Expéditions en route, dernière position et ETA (requête interactive Kafka Streams)")
    public List<LiveView> active() {
        return tracking.activeShipments().stream().map(LiveView::of).toList();
    }

    @GetMapping("/shipments/{id}/live")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Dernière position et ETA d'une expédition")
    public LiveView live(@PathVariable Long id, Authentication auth) {
        check(auth, id);
        LiveStatus s = tracking.live(id).orElseThrow(() -> new ResourceNotFoundException("Position", id));
        return LiveView.of(s);
    }

    @GetMapping("/shipments/{id}/positions")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Trajet parcouru (historique MongoDB)")
    public List<PositionDocument> history(@PathVariable Long id, Authentication auth) {
        check(auth, id);
        return tracking.history(id);
    }

    @GetMapping("/stats")
    @PreAuthorize("hasAnyRole('ADMIN','DISPATCHER')")
    public Map<String, Object> stats() {
        List<LiveStatus> active = tracking.activeShipments();
        return Map.of("inTransit", active.size(), "delayRisk", active.stream().filter(LiveStatus::delayRisk).count());
    }

    private void check(Authentication auth, Long id) {
        if (!tracking.canSee(auth, id)) {
            throw new AccessDeniedException("Expédition d'un autre compte");
        }
    }
}
