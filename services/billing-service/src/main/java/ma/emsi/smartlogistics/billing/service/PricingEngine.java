package ma.emsi.smartlogistics.billing.service;

import ma.emsi.smartlogistics.billing.domain.Tariff;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Calcul du prix d'un transport (fonction pure, testée seule) :
 * frais fixes + distance (dégressive au-delà de 200 km) + poids, majoration express, puis TVA.
 */
public final class PricingEngine {

    public record Breakdown(BigDecimal baseFee, BigDecimal distanceCost, BigDecimal weightCost, BigDecimal serviceSurcharge,
                            BigDecimal totalHt, BigDecimal tva, BigDecimal totalTtc, String tariffVersion) {
    }

    private PricingEngine() {
    }

    public static Breakdown quote(Tariff t, double distanceKm, double weightKg, String serviceLevel) {
        if (distanceKm <= 0 || weightKg <= 0) {
            throw new IllegalArgumentException("La distance et le poids doivent être strictement positifs");
        }
        double shortKm = Math.min(distanceKm, Tariff.DEGRESSIVE_FROM_KM);
        double longKm = Math.max(0, distanceKm - Tariff.DEGRESSIVE_FROM_KM);
        BigDecimal distance = t.getPerKm().multiply(BigDecimal.valueOf(shortKm))
                .add(t.getPerKmLong().multiply(BigDecimal.valueOf(longKm)));
        BigDecimal weight = t.getPerKg().multiply(BigDecimal.valueOf(weightKg));
        BigDecimal subtotal = t.getBaseFee().add(distance).add(weight);
        BigDecimal surcharge = "EXPRESS".equalsIgnoreCase(serviceLevel)
                ? subtotal.multiply(t.getExpressSurchargePct()).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;
        BigDecimal ht = money(subtotal.add(surcharge));
        BigDecimal tva = money(ht.multiply(t.getTvaRate()));
        return new Breakdown(money(t.getBaseFee()), money(distance), money(weight), money(surcharge), ht, tva, ht.add(tva),
                t.getVersion());
    }

    static BigDecimal money(BigDecimal v) {
        return v.setScale(2, RoundingMode.HALF_UP);
    }
}
