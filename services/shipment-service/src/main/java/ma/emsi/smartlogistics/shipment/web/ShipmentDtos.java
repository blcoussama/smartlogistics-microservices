package ma.emsi.smartlogistics.shipment.web;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import ma.emsi.smartlogistics.events.ShipmentStatus;
import ma.emsi.smartlogistics.shipment.domain.City;
import ma.emsi.smartlogistics.shipment.domain.Shipment;
import ma.emsi.smartlogistics.shipment.domain.ShipmentHistory;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/** Objets d'échange de l'API des expéditions. */
public final class ShipmentDtos {

    private ShipmentDtos() {
    }

    public record CreateShipmentRequest(
            Long clientId,
            @NotBlank(message = "La ville de départ est obligatoire") String originCity,
            @NotBlank(message = "La ville d'arrivée est obligatoire") String destinationCity,
            @DecimalMin(value = "0.1", message = "Le poids doit être d'au moins 0,1 kg")
            @DecimalMax(value = "25000", message = "Le poids ne peut dépasser 25 000 kg") double weightKg,
            @Size(max = 255) String description,
            @NotNull(message = "Le niveau de service est obligatoire") Shipment.ServiceLevel serviceLevel,
            @Future(message = "La date de livraison souhaitée doit être dans le futur") Instant requestedDeliveryAt) {
    }

    public record QuoteRequest(@NotBlank String originCity, @NotBlank String destinationCity,
                               @DecimalMin("0.1") @DecimalMax("25000") double weightKg,
                               @NotNull Shipment.ServiceLevel serviceLevel) {
    }

    public record QuoteResponse(String originCity, String destinationCity, double distanceKm, BigDecimal totalHt, BigDecimal tva,
                                BigDecimal totalTtc, String currency, String source, String tariffVersion, Instant estimatedDeliveryAt) {
    }

    public record AssignRequest(@NotNull(message = "Le véhicule est obligatoire") Long vehicleId,
                                @NotNull(message = "Le chauffeur est obligatoire") Long driverId) {
    }

    public record StatusChangeRequest(@NotNull ShipmentStatus status, @Size(max = 255) String comment) {
    }

    public record HistoryEntry(ShipmentStatus status, String changedBy, String comment, Instant occurredAt) {
        public static HistoryEntry of(ShipmentHistory h) {
            return new HistoryEntry(h.getStatus(), h.getChangedBy(), h.getComment(), h.getOccurredAt());
        }
    }

    public record CityView(String code, String label, double lat, double lng) {
        public static CityView of(City c) {
            return new CityView(c.name(), c.label(), c.lat(), c.lng());
        }
    }

    public record ShipmentResponse(Long id, String trackingNumber, Long clientId, String clientName, boolean clientVerified,
                                   CityView origin, CityView destination, double distanceKm, double weightKg, String description,
                                   Shipment.ServiceLevel serviceLevel, ShipmentStatus status, Long vehicleId, Long driverId,
                                   BigDecimal priceHt, BigDecimal priceTtc, String pricingSource, Instant plannedDeliveryAt,
                                   Instant deliveredAt, boolean delayed, Instant createdAt, Instant updatedAt,
                                   List<HistoryEntry> history) {
        public static ShipmentResponse of(Shipment s, boolean withHistory) {
            return new ShipmentResponse(s.getId(), s.getTrackingNumber(), s.getClientId(), s.getClientName(), s.isClientVerified(),
                    CityView.of(s.getOriginCity()), CityView.of(s.getDestinationCity()), s.getDistanceKm(), s.getWeightKg(),
                    s.getDescription(), s.getServiceLevel(), s.getStatus(), s.getVehicleId(), s.getDriverId(), s.getPriceHt(),
                    s.getPriceTtc(), s.getPricingSource(), s.getPlannedDeliveryAt(), s.getDeliveredAt(), s.isDelayed(),
                    s.getCreatedAt(), s.getUpdatedAt(),
                    withHistory ? s.getHistory().stream().map(HistoryEntry::of).toList() : List.of());
        }
    }

    public record DailyCount(String day, long count) {
    }

    public record ShipmentStats(long total, Map<String, Long> byStatus, long delayed, BigDecimal deliveredRevenue,
                                List<DailyCount> lastSevenDays) {
    }
}
