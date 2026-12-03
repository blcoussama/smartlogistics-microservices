package ma.emsi.smartlogistics.report.batch;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class PunctualityProcessorTest {

    private ActivityLine line(String status, Instant planned, Instant delivered, boolean delayed) {
        return new ActivityLine("SL-1", "Atlas", "Tanger", "Rabat", "STANDARD", 10, null, status, Instant.now(), planned, delivered,
                delayed, null);
    }

    @Test
    void classifiesEachShipment() throws Exception {
        Instant t = Instant.parse("2026-12-03T10:00:00Z");
        var p = DailyReportJobConfig.punctuality();
        assertThat(p.process(line("DELIVERED", t, t.minusSeconds(60), false)).punctuality()).isEqualTo("LIVREE_A_L_HEURE");
        assertThat(p.process(line("DELIVERED", t, t.plusSeconds(60), false)).punctuality()).isEqualTo("LIVREE_EN_RETARD");
        assertThat(p.process(line("IN_TRANSIT", t, null, true)).punctuality()).isEqualTo("EN_COURS_RISQUE_RETARD");
        assertThat(p.process(line("CANCELLED", t, null, false)).punctuality()).isEqualTo("ANNULEE");
    }
}
