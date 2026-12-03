package ma.emsi.smartlogistics.shipment.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import ma.emsi.smartlogistics.events.ShipmentStatus;
import ma.emsi.smartlogistics.shipment.domain.ShipmentSpecifications;
import ma.emsi.smartlogistics.shipment.service.ShipmentService;
import ma.emsi.smartlogistics.shipment.web.ShipmentDtos.AssignRequest;
import ma.emsi.smartlogistics.shipment.web.ShipmentDtos.CityView;
import ma.emsi.smartlogistics.shipment.web.ShipmentDtos.CreateShipmentRequest;
import ma.emsi.smartlogistics.shipment.web.ShipmentDtos.QuoteRequest;
import ma.emsi.smartlogistics.shipment.web.ShipmentDtos.QuoteResponse;
import ma.emsi.smartlogistics.shipment.web.ShipmentDtos.ShipmentResponse;
import ma.emsi.smartlogistics.shipment.web.ShipmentDtos.ShipmentStats;
import ma.emsi.smartlogistics.shipment.web.ShipmentDtos.StatusChangeRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/shipments")
@Tag(name = "Expéditions", description = "Création, tarification, affectation, suivi des statuts")
public class ShipmentController {

    private final ShipmentService service;

    public ShipmentController(ShipmentService service) {
        this.service = service;
    }

    @GetMapping("/cities")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Villes desservies (avec coordonnées)")
    public List<CityView> cities() {
        return service.cities().stream().map(CityView::of).toList();
    }

    @PostMapping("/quote")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Devis : prix calculé par le moteur de tarification (appel gRPC à billing-service)")
    public QuoteResponse quote(@Valid @RequestBody QuoteRequest request) {
        return service.quote(request);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN','DISPATCHER','CLIENT')")
    @Operation(summary = "Créer une expédition (client vérifié par Feign, prix par gRPC, événement Kafka, notification RabbitMQ)")
    public ShipmentResponse create(@Valid @RequestBody CreateShipmentRequest request) {
        return service.create(request);
    }

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Lister les expéditions visibles par le compte (filtres optionnels)")
    public Page<ShipmentResponse> list(@RequestParam(required = false) ShipmentStatus status,
                                       @RequestParam(required = false) Long clientId,
                                       @RequestParam(required = false) Boolean delayed,
                                       @RequestParam(required = false) String q,
                                       @RequestParam(defaultValue = "0") int page,
                                       @RequestParam(defaultValue = "20") int size) {
        var criteria = ShipmentSpecifications.withStatus(status)
                .and(ShipmentSpecifications.forClient(clientId))
                .and(ShipmentSpecifications.delayed(delayed))
                .and(ShipmentSpecifications.trackingContains(q));
        return service.search(criteria, PageRequest.of(page, Math.min(size, 100), Sort.by(Sort.Direction.DESC, "createdAt")), false);
    }

    @GetMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Détail d'une expédition avec son historique")
    public ShipmentResponse get(@PathVariable Long id) {
        return service.get(id);
    }

    @GetMapping("/track/{trackingNumber}")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Retrouver une expédition par son numéro de suivi")
    public ShipmentResponse track(@PathVariable String trackingNumber) {
        return service.byTracking(trackingNumber);
    }

    @PostMapping("/{id}/assign")
    @PreAuthorize("hasAnyRole('ADMIN','DISPATCHER')")
    @Operation(summary = "Affecter un véhicule et un chauffeur (disponibilité et capacité vérifiées par Feign)")
    public ShipmentResponse assign(@PathVariable Long id, @Valid @RequestBody AssignRequest request) {
        return service.assign(id, request.vehicleId(), request.driverId());
    }

    @PostMapping("/{id}/status")
    @PreAuthorize("hasAnyRole('ADMIN','DISPATCHER','DRIVER','CLIENT')")
    @Operation(summary = "Faire avancer le statut (machine à états ; droits selon le rôle)")
    public ShipmentResponse changeStatus(@PathVariable Long id, @Valid @RequestBody StatusChangeRequest request) {
        return service.changeStatus(id, request.status(), request.comment());
    }

    @GetMapping("/stats")
    @PreAuthorize("hasAnyRole('ADMIN','DISPATCHER')")
    @Operation(summary = "Indicateurs du tableau de bord")
    public ShipmentStats stats() {
        return service.stats();
    }

}
