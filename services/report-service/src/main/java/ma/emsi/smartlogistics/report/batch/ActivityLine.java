package ma.emsi.smartlogistics.report.batch;

import java.math.BigDecimal;
import java.time.Instant;

/** Une ligne du rapport d'activité (expédition créée ou livrée le jour du rapport). */
public record ActivityLine(String trackingNumber, String clientName, String originCity, String destinationCity,
                           String serviceLevel, double weightKg, BigDecimal priceTtc, String status, Instant createdAt,
                           Instant plannedDeliveryAt, Instant deliveredAt, boolean delayed, String punctuality) {
}
