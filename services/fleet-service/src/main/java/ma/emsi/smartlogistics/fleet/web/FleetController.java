package ma.emsi.smartlogistics.fleet.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import ma.emsi.smartlogistics.fleet.domain.Driver;
import ma.emsi.smartlogistics.fleet.domain.Vehicle;
import ma.emsi.smartlogistics.fleet.service.FleetService;
import ma.emsi.smartlogistics.fleet.web.FleetDtos.DriverRequest;
import ma.emsi.smartlogistics.fleet.web.FleetDtos.DriverResponse;
import ma.emsi.smartlogistics.fleet.web.FleetDtos.FleetStats;
import ma.emsi.smartlogistics.fleet.web.FleetDtos.VehicleRequest;
import ma.emsi.smartlogistics.fleet.web.FleetDtos.VehicleResponse;
import ma.emsi.smartlogistics.starter.CurrentUser;
import ma.emsi.smartlogistics.starter.ResourceNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/fleet")
@Tag(name = "Flotte", description = "Véhicules et chauffeurs")
public class FleetController {

    private final FleetService service;

    public FleetController(FleetService service) {
        this.service = service;
    }

    @GetMapping("/vehicles")
    @PreAuthorize("hasAnyRole('ADMIN','DISPATCHER')")
    @Operation(summary = "Lister les véhicules (filtre optionnel par statut)")
    public List<VehicleResponse> vehicles(@RequestParam(required = false) Vehicle.Status status) {
        return service.vehicles(status);
    }

    @GetMapping("/vehicles/{id}")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Détail d'un véhicule (utilisé aussi par shipment-service via Feign)")
    public VehicleResponse vehicle(@PathVariable Long id) {
        return service.vehicle(id);
    }

    @PostMapping("/vehicles")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Ajouter un véhicule")
    public VehicleResponse createVehicle(@Valid @RequestBody VehicleRequest r) {
        return service.createVehicle(r);
    }

    @PutMapping("/vehicles/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Modifier un véhicule")
    public VehicleResponse updateVehicle(@PathVariable Long id, @Valid @RequestBody VehicleRequest r) {
        return service.updateVehicle(id, r);
    }

    @PatchMapping("/vehicles/{id}/status")
    @PreAuthorize("hasAnyRole('ADMIN','DISPATCHER')")
    @Operation(summary = "Mettre un véhicule en maintenance ou le rendre disponible")
    public VehicleResponse setVehicleStatus(@PathVariable Long id, @RequestParam Vehicle.Status status) {
        return service.setVehicleStatus(id, status);
    }

    @GetMapping("/drivers")
    @PreAuthorize("hasAnyRole('ADMIN','DISPATCHER')")
    @Operation(summary = "Lister les chauffeurs (filtre optionnel par statut)")
    public List<DriverResponse> drivers(@RequestParam(required = false) Driver.Status status) {
        return service.drivers(status);
    }

    @GetMapping("/drivers/me")
    @PreAuthorize("hasRole('DRIVER')")
    @Operation(summary = "Fiche du chauffeur connecté")
    public DriverResponse me() {
        Long id = CurrentUser.driverId().orElseThrow(() -> new ResourceNotFoundException("Chauffeur rattaché au compte", CurrentUser.username()));
        return service.driver(id);
    }

    @GetMapping("/drivers/{id}")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Détail d'un chauffeur (utilisé aussi par shipment-service via Feign)")
    public DriverResponse driver(@PathVariable Long id) {
        return service.driver(id);
    }

    @PostMapping("/drivers")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Ajouter un chauffeur")
    public DriverResponse createDriver(@Valid @RequestBody DriverRequest r) {
        return service.createDriver(r);
    }

    @PutMapping("/drivers/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Modifier un chauffeur")
    public DriverResponse updateDriver(@PathVariable Long id, @Valid @RequestBody DriverRequest r) {
        return service.updateDriver(id, r);
    }

    @PatchMapping("/drivers/{id}/status")
    @PreAuthorize("hasAnyRole('ADMIN','DISPATCHER')")
    @Operation(summary = "Mettre un chauffeur en repos ou le rendre disponible")
    public DriverResponse setDriverStatus(@PathVariable Long id, @RequestParam Driver.Status status) {
        return service.setDriverStatus(id, status);
    }

    @GetMapping("/stats")
    @PreAuthorize("hasAnyRole('ADMIN','DISPATCHER')")
    @Operation(summary = "Indicateurs : véhicules et chauffeurs par statut")
    public FleetStats stats() {
        return service.stats();
    }
}
