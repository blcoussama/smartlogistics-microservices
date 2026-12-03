package ma.emsi.smartlogistics.report;

import ma.emsi.smartlogistics.events.ShipmentEvent;
import ma.emsi.smartlogistics.events.ShipmentStatus;
import ma.emsi.smartlogistics.events.Topics;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.support.serializer.JsonSerializer;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Événements Kafka → modèle de lecture → job Spring Batch (CSV + indicateurs), PostgreSQL et Kafka réels. */
@SpringBootTest(properties = {"spring.cloud.config.enabled=false", "eureka.client.enabled=false",
        "app.security.jwk-set-uri=http://localhost:1/certs", "app.reports.dir=target/reports-it"})
@AutoConfigureMockMvc
@Testcontainers
class ReportFlowIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");
    @Container
    @ServiceConnection
    static KafkaContainer kafka = new KafkaContainer("apache/kafka:4.1.0");

    @Autowired
    MockMvc mvc;
    @Autowired
    JdbcClient jdbc;

    private static ShipmentEvent event(long id, ShipmentStatus status, String type, Instant planned, Instant delivered, Instant at) {
        return new ShipmentEvent("e-" + id + status, type, id, "SL-2026-%06d".formatted(id), 1L, "Atlas Textiles",
                "a@example.com", status, 3L, 2L, "Tanger", 35.76, -5.83, "Casablanca", 33.57, -7.59, 250, "STANDARD",
                new BigDecimal("1335.84"), planned, delivered, false, at);
    }

    @Test
    void eventsAreProjectedThenTheBatchJobProducesTheDailyReport() throws Exception {
        Instant now = Instant.now();
        try (KafkaProducer<String, Object> producer = new KafkaProducer<>(Map.of(
                ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, kafka.getBootstrapServers(),
                ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class,
                ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, JsonSerializer.class,
                JsonSerializer.ADD_TYPE_INFO_HEADERS, false))) {
            // 1 : livrée à l'heure ; 2 : livrée en retard ; 3 : créée, en cours
            producer.send(new ProducerRecord<>(Topics.SHIPMENT_EVENTS, "1", event(1, ShipmentStatus.CREATED, ShipmentEvent.CREATED, now.plusSeconds(7200), null, now.minusSeconds(60)))).get();
            producer.send(new ProducerRecord<>(Topics.SHIPMENT_EVENTS, "1", event(1, ShipmentStatus.DELIVERED, ShipmentEvent.STATUS_CHANGED, now.plusSeconds(7200), now, now))).get();
            producer.send(new ProducerRecord<>(Topics.SHIPMENT_EVENTS, "2", event(2, ShipmentStatus.CREATED, ShipmentEvent.CREATED, now.minusSeconds(30), null, now.minusSeconds(50)))).get();
            producer.send(new ProducerRecord<>(Topics.SHIPMENT_EVENTS, "2", event(2, ShipmentStatus.DELIVERED, ShipmentEvent.STATUS_CHANGED, now.minusSeconds(30), now, now))).get();
            producer.send(new ProducerRecord<>(Topics.SHIPMENT_EVENTS, "3", event(3, ShipmentStatus.CREATED, ShipmentEvent.CREATED, now.plusSeconds(7200), null, now))).get();
        }
        await().atMost(Duration.ofSeconds(30)).until(() ->
                jdbc.sql("SELECT count(*) FROM shipment_facts WHERE status = 'DELIVERED'").query(Long.class).single() == 2
                        && jdbc.sql("SELECT count(*) FROM shipment_facts").query(Long.class).single() == 3);

        LocalDate today = LocalDate.now(ZoneId.of("Africa/Casablanca"));
        mvc.perform(post("/api/reports/daily/run").param("day", today.toString()).with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.steps[0].name").value("exportShipments"))
                .andExpect(jsonPath("$.steps[0].read").value(3))
                .andExpect(jsonPath("$.steps[0].written").value(3));

        mvc.perform(get("/api/reports/daily/" + today).with(jwt().authorities(new SimpleGrantedAuthority("ROLE_DISPATCHER"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.created").value(3))
                .andExpect(jsonPath("$.delivered").value(2))
                .andExpect(jsonPath("$.onTime").value(1))
                .andExpect(jsonPath("$.onTimeRate").value(50.0))
                .andExpect(jsonPath("$.revenueTtc").value(2671.68))
                .andExpect(jsonPath("$.topRoutes").value("Tanger → Casablanca (3)"));

        String csv = mvc.perform(get("/api/reports/daily/" + today + "/csv").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/csv"))
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        assertThat(csv.lines()).hasSize(4);
        assertThat(csv).contains("LIVREE_A_L_HEURE").contains("LIVREE_EN_RETARD").contains("EN_COURS");

        // Régénération du même jour : nouvelle exécution, rapport écrasé ; historique des exécutions conservé.
        mvc.perform(post("/api/reports/daily/run").param("day", today.toString()).with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(jsonPath("$.status").value("COMPLETED"));
        mvc.perform(get("/api/reports/executions").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(jsonPath("$.length()").value(2));
        mvc.perform(post("/api/reports/daily/run").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_DISPATCHER"))))
                .andExpect(status().isForbidden());
    }
}
