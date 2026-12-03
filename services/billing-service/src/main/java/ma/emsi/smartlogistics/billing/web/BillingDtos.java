package ma.emsi.smartlogistics.billing.web;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import ma.emsi.smartlogistics.billing.domain.Invoice;
import ma.emsi.smartlogistics.billing.domain.Tariff;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class BillingDtos {

    private BillingDtos() {
    }

    public record TariffRequest(@NotNull @DecimalMin("0") BigDecimal baseFee, @NotNull @DecimalMin("0") BigDecimal perKm,
                                @NotNull @DecimalMin("0") BigDecimal perKmLong, @NotNull @DecimalMin("0") BigDecimal perKg,
                                @NotNull @DecimalMin("0") @DecimalMax("200") BigDecimal expressSurchargePct,
                                @NotNull @DecimalMin("0") @DecimalMax("1") BigDecimal tvaRate) {
    }

    public record TariffResponse(Long id, String version, BigDecimal baseFee, BigDecimal perKm, BigDecimal perKmLong,
                                 double degressiveFromKm, BigDecimal perKg, BigDecimal expressSurchargePct, BigDecimal tvaRate,
                                 boolean active, String createdBy, Instant createdAt) {
        public static TariffResponse of(Tariff t) {
            return new TariffResponse(t.getId(), t.getVersion(), t.getBaseFee(), t.getPerKm(), t.getPerKmLong(),
                    Tariff.DEGRESSIVE_FROM_KM, t.getPerKg(), t.getExpressSurchargePct(), t.getTvaRate(), t.isActive(),
                    t.getCreatedBy(), t.getCreatedAt());
        }
    }

    public record SimulationRequest(@DecimalMin("0.1") double distanceKm, @DecimalMin("0.1") double weightKg,
                                    @NotNull String serviceLevel) {
    }

    public record InvoiceResponse(Long id, String number, Long shipmentId, String trackingNumber, Long clientId,
                                  String clientName, String route, double weightKg, String serviceLevel, BigDecimal amountHt,
                                  BigDecimal tva, BigDecimal amountTtc, String currency, Invoice.Status status,
                                  Instant deliveredAt, Instant issuedAt, Instant paidAt) {
        public static InvoiceResponse of(Invoice i) {
            return new InvoiceResponse(i.getId(), i.getNumber(), i.getShipmentId(), i.getTrackingNumber(), i.getClientId(),
                    i.getClientName(), i.getRoute(), i.getWeightKg(), i.getServiceLevel(), i.getAmountHt(), i.getTva(),
                    i.getAmountTtc(), i.getCurrency(), i.getStatus(), i.getDeliveredAt(), i.getIssuedAt(), i.getPaidAt());
        }
    }

    public record MonthlyRevenue(String month, BigDecimal totalTtc) {
    }

    public record BillingStats(long issued, long paid, BigDecimal outstandingTtc, BigDecimal paidTtc,
                               List<MonthlyRevenue> revenueByMonth) {
    }
}
