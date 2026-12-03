package ma.emsi.smartlogistics.shipment.service;

import ma.emsi.smartlogistics.events.ShipmentEvent;
import ma.emsi.smartlogistics.events.ShipmentStatus;
import ma.emsi.smartlogistics.events.TrackingAlert;
import ma.emsi.smartlogistics.shipment.client.ClientGateway;
import ma.emsi.smartlogistics.shipment.client.FleetGateway;
import ma.emsi.smartlogistics.shipment.client.PricingGateway;
import ma.emsi.smartlogistics.shipment.client.RemoteDtos.ClientInfo;
import ma.emsi.smartlogistics.shipment.client.RemoteDtos.DriverInfo;
import ma.emsi.smartlogistics.shipment.client.RemoteDtos.VehicleInfo;
import ma.emsi.smartlogistics.shipment.domain.City;
import ma.emsi.smartlogistics.shipment.domain.Shipment;
import ma.emsi.smartlogistics.shipment.domain.ShipmentRepository;
import ma.emsi.smartlogistics.shipment.domain.ShipmentSpecifications;
import ma.emsi.smartlogistics.shipment.messaging.ShipmentChanged;
import ma.emsi.smartlogistics.shipment.web.ShipmentDtos.CreateShipmentRequest;
import ma.emsi.smartlogistics.shipment.web.ShipmentDtos.DailyCount;
import ma.emsi.smartlogistics.shipment.web.ShipmentDtos.QuoteRequest;
import ma.emsi.smartlogistics.shipment.web.ShipmentDtos.QuoteResponse;
import ma.emsi.smartlogistics.shipment.web.ShipmentDtos.ShipmentResponse;
import ma.emsi.smartlogistics.shipment.web.ShipmentDtos.ShipmentStats;
import ma.emsi.smartlogistics.starter.BusinessRuleException;
import ma.emsi.smartlogistics.starter.CurrentUser;
import ma.emsi.smartlogistics.starter.ResourceNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** Règles métier des expéditions : création tarifée, affectation vérifiée, machine à états, droits par rôle. */
@Service
@Transactional
public class ShipmentService {

    private static final Logger log = LoggerFactory.getLogger(ShipmentService.class);
    private static final ZoneId ZONE = ZoneId.of("Africa/Casablanca");
    private static final java.time.format.DateTimeFormatter HOUR =
            java.time.format.DateTimeFormatter.ofPattern("dd/MM à HH:mm", java.util.Locale.FRANCE).withZone(ZONE);
    /** Vitesse moyenne retenue pour estimer la durée de transport. */
    static final double AVERAGE_SPEED_KMH = 65.0;
    private static final Set<ShipmentStatus> DRIVER_TARGETS = EnumSet.of(ShipmentStatus.PICKED_UP, ShipmentStatus.IN_TRANSIT,
            ShipmentStatus.DELIVERED);

    private final ShipmentRepository repository;
    private final ClientGateway clients;
    private final FleetGateway fleet;
    private final PricingGateway pricing;
    private final ApplicationEventPublisher events;

    public ShipmentService(ShipmentRepository repository, ClientGateway clients, FleetGateway fleet, PricingGateway pricing,
                           ApplicationEventPublisher events) {
        this.repository = repository;
        this.clients = clients;
        this.fleet = fleet;
        this.pricing = pricing;
        this.events = events;
    }

    // ------------------------------------------------------------------ tarification

    @Transactional(readOnly = true)
    public QuoteResponse quote(QuoteRequest r) {
        City from = city(r.originCity());
        City to = city(r.destinationCity());
        if (from == to) {
            throw new BusinessRuleException("La ville de départ et la ville d'arrivée doivent être différentes");
        }
        double distance = from.roadDistanceTo(to);
        PricingGateway.Quote q = pricing.quote(distance, r.weightKg(), r.serviceLevel().name(), from.label(), to.label());
        return new QuoteResponse(from.label(), to.label(), distance, q.totalHt(), q.tva(), q.totalTtc(), "MAD", q.source(),
                q.tariffVersion(), defaultDelivery(distance, r.serviceLevel()));
    }

    /** Délai standard : transport à 65 km/h + 24 h de préparation (4 h en express). */
    static Instant defaultDelivery(double distanceKm, Shipment.ServiceLevel level) {
        long transitMinutes = Math.round(distanceKm / AVERAGE_SPEED_KMH * 60);
        long handling = level == Shipment.ServiceLevel.EXPRESS ? 4 * 60 : 24 * 60;
        return Instant.now().plus(Duration.ofMinutes(transitMinutes + handling)).truncatedTo(ChronoUnit.MINUTES);
    }

    // ------------------------------------------------------------------ création

    public ShipmentResponse create(CreateShipmentRequest r) {
        Long clientId = resolveClientId(r.clientId());
        ClientInfo client = clients.find(clientId);
        if (client.verified() && !client.active()) {
            throw new BusinessRuleException("Le client " + client.companyName() + " est désactivé");
        }
        City from = city(r.originCity());
        City to = city(r.destinationCity());
        Instant planned = r.requestedDeliveryAt() != null ? r.requestedDeliveryAt()
                : defaultDelivery(from.roadDistanceTo(to), r.serviceLevel());

        Shipment s = new Shipment(clientId, client.companyName(), client.email(), client.verified(), from, to, r.weightKg(),
                r.description(), r.serviceLevel(), planned);
        PricingGateway.Quote q = pricing.quote(s.getDistanceKm(), r.weightKg(), r.serviceLevel().name(), from.label(), to.label());
        s.price(q.totalHt(), q.totalTtc(), q.source());
        s.recordCreation(CurrentUser.username());
        repository.saveAndFlush(s);
        s.assignTrackingNumber();
        publish(s, ShipmentEvent.CREATED);
        log.info("Expédition {} créée pour {} ({} → {}, {} MAD, tarif {})", s.getTrackingNumber(), client.companyName(),
                from.label(), to.label(), q.totalTtc(), q.source());
        return ShipmentResponse.of(s, true);
    }

    // ------------------------------------------------------------------ affectation

    public ShipmentResponse assign(Long id, Long vehicleId, Long driverId) {
        Shipment s = find(id);
        VehicleInfo v = fleet.vehicle(vehicleId);
        DriverInfo d = fleet.driver(driverId);
        boolean vehicleFree = "AVAILABLE".equals(v.status()) || id.equals(v.currentShipmentId());
        boolean driverFree = "AVAILABLE".equals(d.status()) || id.equals(d.currentShipmentId());
        if (!vehicleFree) {
            throw new BusinessRuleException("Le véhicule " + v.plateNumber() + " n'est pas disponible (" + v.status() + ")");
        }
        if (!driverFree) {
            throw new BusinessRuleException("Le chauffeur " + d.fullName() + " n'est pas disponible (" + d.status() + ")");
        }
        if (v.capacityKg() < s.getWeightKg()) {
            throw new BusinessRuleException("Capacité insuffisante : " + v.capacityKg() + " kg pour " + s.getWeightKg() + " kg");
        }
        s.assign(vehicleId, driverId, CurrentUser.username());
        publish(s, ShipmentEvent.ASSIGNED);
        return ShipmentResponse.of(s, true);
    }

    // ------------------------------------------------------------------ statuts

    public ShipmentResponse changeStatus(Long id, ShipmentStatus target, String comment) {
        Shipment s = find(id);
        boolean manager = CurrentUser.hasRole("ADMIN") || CurrentUser.hasRole("DISPATCHER");
        if (!manager) {
            if (CurrentUser.hasRole("DRIVER")) {
                boolean own = CurrentUser.driverId().map(dId -> dId.equals(s.getDriverId())).orElse(false);
                if (!own || !DRIVER_TARGETS.contains(target)) {
                    throw new AccessDeniedException("Un chauffeur ne fait avancer que ses propres livraisons");
                }
            } else if (CurrentUser.hasRole("CLIENT")) {
                boolean own = CurrentUser.clientId().map(cId -> cId.equals(s.getClientId())).orElse(false);
                if (!own || target != ShipmentStatus.CANCELLED) {
                    throw new AccessDeniedException("Un client ne peut qu'annuler ses propres expéditions");
                }
            } else {
                throw new AccessDeniedException("Action non autorisée");
            }
        }
        s.changeStatus(target, CurrentUser.username(), comment);
        publish(s, ShipmentEvent.STATUS_CHANGED);
        return ShipmentResponse.of(s, true);
    }

    /** Alerte Kafka Streams : risque de retard détecté en route. */
    public void onDelayAlert(TrackingAlert alert) {
        repository.findById(alert.shipmentId()).ifPresent(s -> {
            if (!s.isDelayed() && s.getStatus().isActive()) {
                s.markDelayRisk("Risque de retard : arrivée estimée le %s, soit %d min après l'heure prévue"
                        .formatted(HOUR.format(alert.estimatedArrival()), alert.delayMinutes()));
                publish(s, ShipmentEvent.DELAYED);
                log.warn("Expédition {} signalée en retard ({} min)", s.getTrackingNumber(), alert.delayMinutes());
            }
        });
    }

    // ------------------------------------------------------------------ lecture

    @Transactional(readOnly = true)
    public ShipmentResponse get(Long id) {
        Shipment s = find(id);
        checkCanRead(s);
        return ShipmentResponse.of(s, true);
    }

    @Transactional(readOnly = true)
    public ShipmentResponse byTracking(String trackingNumber) {
        Shipment s = repository.findByTrackingNumber(trackingNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Expédition", trackingNumber));
        checkCanRead(s);
        return ShipmentResponse.of(s, true);
    }

    @Transactional(readOnly = true)
    public Page<ShipmentResponse> search(Specification<Shipment> criteria, Pageable pageable, boolean withHistory) {
        return repository.findAll(scope().and(criteria), pageable).map(s -> ShipmentResponse.of(s, withHistory));
    }

    @Transactional(readOnly = true)
    public ShipmentStats stats() {
        Map<String, Long> byStatus = new LinkedHashMap<>();
        Arrays.stream(ShipmentStatus.values()).forEach(st -> byStatus.put(st.name(), repository.countByStatus(st)));
        LocalDate today = LocalDate.now(ZONE);
        Instant since = today.minusDays(6).atStartOfDay(ZONE).toInstant();
        Map<LocalDate, Long> counted = repository.createdSince(since).stream()
                .collect(Collectors.groupingBy(i -> i.atZone(ZONE).toLocalDate(), Collectors.counting()));
        List<DailyCount> days = today.minusDays(6).datesUntil(today.plusDays(1))
                .map(d -> new DailyCount(d.toString(), counted.getOrDefault(d, 0L))).toList();
        return new ShipmentStats(repository.count(), byStatus, repository.countByDelayedTrue(), repository.deliveredRevenue(), days);
    }

    public List<City> cities() {
        return List.of(City.values());
    }

    // ------------------------------------------------------------------ outils

    /** Périmètre de lecture selon le rôle : un client ne voit que ses expéditions, un chauffeur que les siennes. */
    private Specification<Shipment> scope() {
        if (CurrentUser.hasRole("ADMIN") || CurrentUser.hasRole("DISPATCHER")) {
            return Specification.where(null);
        }
        if (CurrentUser.hasRole("DRIVER")) {
            return ShipmentSpecifications.forDriver(CurrentUser.driverId().orElse(-1L));
        }
        return ShipmentSpecifications.forClient(CurrentUser.clientId().orElse(-1L));
    }

    private void checkCanRead(Shipment s) {
        if (CurrentUser.hasRole("ADMIN") || CurrentUser.hasRole("DISPATCHER")) {
            return;
        }
        boolean own = CurrentUser.hasRole("DRIVER")
                ? CurrentUser.driverId().map(d -> d.equals(s.getDriverId())).orElse(false)
                : CurrentUser.clientId().map(c -> c.equals(s.getClientId())).orElse(false);
        if (!own) {
            throw new AccessDeniedException("Expédition d'un autre compte");
        }
    }

    private Long resolveClientId(Long requested) {
        if (CurrentUser.hasRole("ADMIN") || CurrentUser.hasRole("DISPATCHER")) {
            if (requested == null) {
                throw new IllegalArgumentException("Le client est obligatoire");
            }
            return requested;
        }
        return CurrentUser.clientId().orElseThrow(() -> new AccessDeniedException("Compte non rattaché à un client"));
    }

    private Shipment find(Long id) {
        return repository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Expédition", id));
    }

    private static City city(String value) {
        return City.of(value).orElseThrow(() -> new IllegalArgumentException("Ville inconnue : " + value));
    }

    private void publish(Shipment s, String type) {
        events.publishEvent(new ShipmentChanged(toEvent(s, type)));
    }

    static ShipmentEvent toEvent(Shipment s, String type) {
        return new ShipmentEvent(UUID.randomUUID().toString(), type, s.getId(), s.getTrackingNumber(), s.getClientId(),
                s.getClientName(), s.getClientEmail(), s.getStatus(), s.getVehicleId(), s.getDriverId(),
                s.getOriginCity().label(), s.getOriginCity().lat(), s.getOriginCity().lng(),
                s.getDestinationCity().label(), s.getDestinationCity().lat(), s.getDestinationCity().lng(),
                s.getWeightKg(), s.getServiceLevel().name(), s.getPriceTtc(), s.getPlannedDeliveryAt(), s.getDeliveredAt(),
                s.isDelayed(), Instant.now());
    }

}
