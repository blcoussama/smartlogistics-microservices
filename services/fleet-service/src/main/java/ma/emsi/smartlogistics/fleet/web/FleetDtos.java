package ma.emsi.smartlogistics.fleet.web;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import ma.emsi.smartlogistics.fleet.domain.Driver;
import ma.emsi.smartlogistics.fleet.domain.Vehicle;

import java.util.Map;

/** Objets d'échange de l'API de la flotte. */
public final class FleetDtos {

    private FleetDtos() {
    }

    public record VehicleRequest(
            @NotBlank @Pattern(regexp = "^[0-9]{1,6}-[A-Z]-[0-9]{1,2}$", message = "Immatriculation au format 12345-A-1") String plateNumber,
            @NotNull Vehicle.Type type,
            @NotBlank @Size(max = 60) String model,
            @Positive(message = "La capacité doit être positive") double capacityKg,
            @NotBlank @Size(max = 60) String homeCity) {
    }

    public record VehicleResponse(Long id, String plateNumber, Vehicle.Type type, String model, double capacityKg,
                                  Vehicle.Status status, Long currentShipmentId, String homeCity) {
        public static VehicleResponse of(Vehicle v) {
            return new VehicleResponse(v.getId(), v.getPlateNumber(), v.getType(), v.getModel(), v.getCapacityKg(), v.getStatus(),
                    v.getCurrentShipmentId(), v.getHomeCity());
        }
    }

    public record DriverRequest(
            @NotBlank @Size(max = 60) String firstName,
            @NotBlank @Size(max = 60) String lastName,
            @NotBlank @Size(max = 30) String licenseNumber,
            @Pattern(regexp = "^\\+?[0-9 ]{8,20}$", message = "Téléphone invalide") String phone,
            @Email String email) {
    }

    public record DriverResponse(Long id, String firstName, String lastName, String fullName, String licenseNumber, String phone,
                                 String email, Driver.Status status, Long currentShipmentId) {
        public static DriverResponse of(Driver d) {
            return new DriverResponse(d.getId(), d.getFirstName(), d.getLastName(), d.fullName(), d.getLicenseNumber(), d.getPhone(),
                    d.getEmail(), d.getStatus(), d.getCurrentShipmentId());
        }
    }

    public record FleetStats(Map<String, Long> vehicles, Map<String, Long> drivers) {
    }
}
