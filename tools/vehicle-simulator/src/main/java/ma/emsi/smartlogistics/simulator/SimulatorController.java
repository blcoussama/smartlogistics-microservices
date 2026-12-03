package ma.emsi.smartlogistics.simulator;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import ma.emsi.smartlogistics.starter.ResourceNotFoundException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Comparator;
import java.util.List;

@RestController
@RequestMapping("/api/simulator")
@Tag(name = "Simulateur GPS", description = "Pilotage des véhicules simulés (démonstration : bouchon, arrêt)")
@PreAuthorize("hasAnyRole('ADMIN','DISPATCHER')")
public class SimulatorController {

    public record TripView(Long shipmentId, String trackingNumber, Long vehicleId, String route, double totalKm,
                           double travelledKm, int progressPct, double speedKmh, boolean paused, boolean arrived) {
        static TripView of(Trip t) {
            return new TripView(t.getShipmentId(), t.getTrackingNumber(), t.getVehicleId(), t.getRoute(),
                    Math.round(t.getTotalKm() * 10) / 10.0, Math.round(t.getTravelledKm() * 10) / 10.0,
                    (int) Math.round(t.progress() * 100), t.getSpeedKmh(), t.isPaused(), t.arrived());
        }
    }

    public record SpeedRequest(@DecimalMin("0") @DecimalMax("130") double speedKmh) {
    }

    private final TripRegistry trips;

    public SimulatorController(TripRegistry trips) {
        this.trips = trips;
    }

    @GetMapping("/trips")
    @Operation(summary = "Trajets simulés en cours")
    public List<TripView> list() {
        return trips.all().stream().map(TripView::of).sorted(Comparator.comparing(TripView::shipmentId)).toList();
    }

    @PostMapping("/trips/{shipmentId}/speed")
    @Operation(summary = "Changer la vitesse d'un véhicule (ex. 15 km/h pour simuler un bouchon et provoquer une alerte de retard)")
    public TripView speed(@PathVariable Long shipmentId, @Valid @RequestBody SpeedRequest r) {
        Trip t = trip(shipmentId);
        t.setSpeedKmh(r.speedKmh());
        return TripView.of(t);
    }

    @PostMapping("/trips/{shipmentId}/pause")
    @Operation(summary = "Arrêter / relancer un véhicule")
    public TripView pause(@PathVariable Long shipmentId) {
        Trip t = trip(shipmentId);
        t.setPaused(!t.isPaused());
        return TripView.of(t);
    }

    private Trip trip(Long id) {
        return trips.get(id).orElseThrow(() -> new ResourceNotFoundException("Trajet simulé", id));
    }
}
