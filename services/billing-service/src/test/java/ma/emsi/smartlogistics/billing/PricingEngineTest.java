package ma.emsi.smartlogistics.billing;

import ma.emsi.smartlogistics.billing.domain.Tariff;
import ma.emsi.smartlogistics.billing.service.PricingEngine;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PricingEngineTest {

    private final Tariff tariff = new Tariff("T-TEST", new BigDecimal("60.00"), new BigDecimal("2.800"), new BigDecimal("2.200"),
            new BigDecimal("0.600"), new BigDecimal("45.00"), new BigDecimal("0.2000"), "test");

    @Test
    void shortDistanceStandard() {
        // 60 + 100 × 2,80 + 50 × 0,60 = 370,00 HT ; TVA 74,00 ; TTC 444,00
        PricingEngine.Breakdown b = PricingEngine.quote(tariff, 100, 50, "STANDARD");
        assertThat(b.totalHt()).isEqualByComparingTo("370.00");
        assertThat(b.tva()).isEqualByComparingTo("74.00");
        assertThat(b.totalTtc()).isEqualByComparingTo("444.00");
        assertThat(b.serviceSurcharge()).isEqualByComparingTo("0");
    }

    @Test
    void longDistanceIsDegressive() {
        // 200 km à 2,80 + 150 km à 2,20 = 560 + 330 = 890
        PricingEngine.Breakdown b = PricingEngine.quote(tariff, 350, 10, "STANDARD");
        assertThat(b.distanceCost()).isEqualByComparingTo("890.00");
        assertThat(b.totalHt()).isEqualByComparingTo("956.00");
    }

    @Test
    void expressAddsSurcharge() {
        // sous-total 370 ; express +45 % = 166,50 ; HT 536,50 ; TTC 643,80
        PricingEngine.Breakdown b = PricingEngine.quote(tariff, 100, 50, "EXPRESS");
        assertThat(b.serviceSurcharge()).isEqualByComparingTo("166.50");
        assertThat(b.totalTtc()).isEqualByComparingTo("643.80");
        assertThat(b.tariffVersion()).isEqualTo("T-TEST");
    }

    @Test
    void rejectsInvalidInput() {
        assertThatThrownBy(() -> PricingEngine.quote(tariff, 0, 10, "STANDARD")).isInstanceOf(IllegalArgumentException.class);
    }
}
