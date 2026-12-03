package ma.emsi.smartlogistics.shipment.graphql;

import ma.emsi.smartlogistics.events.ShipmentStatus;
import ma.emsi.smartlogistics.shipment.domain.City;
import ma.emsi.smartlogistics.shipment.domain.Shipment;
import ma.emsi.smartlogistics.shipment.domain.ShipmentSpecifications;
import ma.emsi.smartlogistics.shipment.service.ShipmentService;
import ma.emsi.smartlogistics.shipment.web.ShipmentDtos.ShipmentResponse;
import ma.emsi.smartlogistics.starter.ResourceNotFoundException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/** Points d'entrée GraphQL (/graphql) ; le périmètre par rôle est le même que pour l'API REST. */
@Controller
public class ShipmentGraphQlController {

    public record ShipmentFilter(ShipmentStatus status, String originCity, String destinationCity, Boolean delayed,
                                 Long clientId, String text, String createdFrom, String createdTo) {
    }

    public record ShipmentPage(List<ShipmentResponse> content, long totalElements, int totalPages, int page) {
    }

    public record StatusCount(String status, long count) {
    }

    public record StatsView(long total, long delayed, double deliveredRevenue, List<StatusCount> byStatus) {
    }

    private final ShipmentService service;

    public ShipmentGraphQlController(ShipmentService service) {
        this.service = service;
    }

    @QueryMapping
    @PreAuthorize("isAuthenticated()")
    public ShipmentPage shipments(@Argument ShipmentFilter filter, @Argument int page, @Argument int size) {
        ShipmentFilter f = filter == null ? new ShipmentFilter(null, null, null, null, null, null, null, null) : filter;
        Specification<Shipment> spec = ShipmentSpecifications.withStatus(f.status())
                .and(ShipmentSpecifications.fromCity(City.of(f.originCity()).orElse(null)))
                .and(ShipmentSpecifications.toCity(City.of(f.destinationCity()).orElse(null)))
                .and(ShipmentSpecifications.delayed(f.delayed()))
                .and(ShipmentSpecifications.forClient(f.clientId()))
                .and(ShipmentSpecifications.trackingContains(f.text()))
                .and(ShipmentSpecifications.createdBetween(parse(f.createdFrom()), parse(f.createdTo())));
        Page<ShipmentResponse> p = service.search(spec, PageRequest.of(page, Math.min(size, 100),
                Sort.by(Sort.Direction.DESC, "createdAt")), true);
        return new ShipmentPage(p.getContent(), p.getTotalElements(), p.getTotalPages(), p.getNumber());
    }

    @QueryMapping
    @PreAuthorize("isAuthenticated()")
    public ShipmentResponse shipment(@Argument String trackingNumber) {
        try {
            return service.byTracking(trackingNumber);
        } catch (ResourceNotFoundException e) {
            return null;
        }
    }

    @QueryMapping
    @PreAuthorize("hasAnyRole('ADMIN','DISPATCHER')")
    public StatsView shipmentStats() {
        var s = service.stats();
        return new StatsView(s.total(), s.delayed(), s.deliveredRevenue().doubleValue(),
                s.byStatus().entrySet().stream().map((Map.Entry<String, Long> e) -> new StatusCount(e.getKey(), e.getValue())).toList());
    }

    private static Instant parse(String iso) {
        return iso == null || iso.isBlank() ? null : Instant.parse(iso);
    }
}
