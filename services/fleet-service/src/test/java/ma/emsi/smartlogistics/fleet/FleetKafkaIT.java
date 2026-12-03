package ma.emsi.smartlogistics.fleet;

import ma.emsi.smartlogistics.events.ShipmentEvent;
import ma.emsi.smartlogistics.events.ShipmentStatus;
import ma.emsi.smartlogistics.events.Topics;
import ma.emsi.smartlogistics.fleet.domain.Driver;
import ma.emsi.smartlogistics.fleet.domain.DriverRepository;
import ma.emsi.smartlogistics.fleet.domain.Vehicle;
import ma.emsi.smartlogistics.fleet.domain.VehicleRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Test d'intégration de la communication asynchrone : un vrai broker Kafka (Testcontainers) et une vraie base.
 * Un événement « affectée » met le véhicule et le chauffeur en mission ; « livrée » les libère.
 */
@SpringBootTest(properties = {"spring.cloud.config.enabled=false", "eureka.client.enabled=false",
        "app.security.jwk-set-uri=http://localhost:1/certs",
        "spring.kafka.producer.value-serializer=org.springframework.kafka.support.serializer.JsonSerializer",
        "spring.kafka.producer.properties.spring.json.add.type.headers=false"})
@AutoConfigureMockMvc
@Testcontainers
class FleetKafkaIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");

    @Container
    @ServiceConnection
    static KafkaContainer kafka = new KafkaContainer("apache/kafka:4.1.0");

    @Autowired
    KafkaTemplate<String, Object> kafkaTemplate;
    @Autowired
    VehicleRepository vehicles;
    @Autowired
    DriverRepository drivers;
    @Autowired
    MockMvc mvc;

    @Test
    void assignmentThenDeliveryUpdatesFleetAvailability() throws Exception {
        kafkaTemplate.send(Topics.SHIPMENT_EVENTS, "100", event(ShipmentEvent.ASSIGNED, ShipmentStatus.ASSIGNED)).get();

        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> {
            assertThat(vehicles.findById(3L).orElseThrow().getStatus()).isEqualTo(Vehicle.Status.ON_MISSION);
            assertThat(drivers.findById(2L).orElseThrow().getStatus()).isEqualTo(Driver.Status.ON_MISSION);
        });

        mvc.perform(get("/api/fleet/vehicles/3").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_DISPATCHER"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ON_MISSION"))
                .andExpect(jsonPath("$.currentShipmentId").value(100));

        kafkaTemplate.send(Topics.SHIPMENT_EVENTS, "100", event(ShipmentEvent.STATUS_CHANGED, ShipmentStatus.DELIVERED)).get();

        await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> {
            assertThat(vehicles.findById(3L).orElseThrow().getStatus()).isEqualTo(Vehicle.Status.AVAILABLE);
            assertThat(drivers.findById(2L).orElseThrow().getStatus()).isEqualTo(Driver.Status.AVAILABLE);
        });
    }

    private static ShipmentEvent event(String type, ShipmentStatus status) {
        return new ShipmentEvent(UUID.randomUUID().toString(), type, 100L, "SL-TEST-0100", 1L, "Atlas Textiles",
                "contact@atlas-textiles.example.com", status, 3L, 2L, "Tanger", 35.76, -5.83, "Casablanca", 33.57, -7.59,
                250, "STANDARD", new BigDecimal("850.00"), Instant.now().plusSeconds(86400), null, false, Instant.now());
    }
}
