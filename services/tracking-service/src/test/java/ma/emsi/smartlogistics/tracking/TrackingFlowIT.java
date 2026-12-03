package ma.emsi.smartlogistics.tracking;

import ma.emsi.smartlogistics.events.ShipmentEvent;
import ma.emsi.smartlogistics.events.ShipmentStatus;
import ma.emsi.smartlogistics.events.Topics;
import ma.emsi.smartlogistics.tracking.live.PositionRepository;
import ma.emsi.smartlogistics.tracking.live.TrackingQueryService;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.eclipse.paho.client.mqttv3.MqttClient;
import org.eclipse.paho.client.mqttv3.MqttMessage;
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.kafka.support.serializer.JsonSerializer;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.images.builder.Transferable;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Chaîne complète : MQTT (Mosquitto) → Kafka → Kafka Streams → MongoDB / tracking.alerts, avec de vrais brokers. */
@SpringBootTest(properties = {"spring.cloud.config.enabled=false", "eureka.client.enabled=false",
        "app.security.jwk-set-uri=http://localhost:1/certs", "spring.kafka.consumer.auto-offset-reset=earliest"})
@AutoConfigureMockMvc
@Testcontainers
class TrackingFlowIT {

    @Container
    @ServiceConnection
    static KafkaContainer kafka = new KafkaContainer("apache/kafka:4.1.0");
    @Container
    @ServiceConnection
    static MongoDBContainer mongo = new MongoDBContainer("mongo:8.0");
    @Container
    static GenericContainer<?> mosquitto = new GenericContainer<>("eclipse-mosquitto:2")
            .withCopyToContainer(Transferable.of("listener 1883\nallow_anonymous true\n"), "/mosquitto/config/mosquitto.conf")
            .withExposedPorts(1883);

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry r) {
        r.add("app.mqtt.url", () -> "tcp://" + mosquitto.getHost() + ":" + mosquitto.getMappedPort(1883));
        r.add("spring.kafka.streams.state-dir", () -> System.getProperty("java.io.tmpdir") + "/streams-it-" + System.nanoTime());
    }

    @Autowired
    MockMvc mvc;
    @Autowired
    PositionRepository positions;
    @Autowired
    TrackingQueryService tracking;

    @Test
    void gpsOverMqttFlowsToMongoAndRaisesADelayAlert() throws Exception {
        Instant now = Instant.now();
        ShipmentEvent inTransit = new ShipmentEvent("e1", ShipmentEvent.STATUS_CHANGED, 7L, "SL-2026-000007", 5L, "Oujda Agro",
                "contact@oujda.example.com", ShipmentStatus.IN_TRANSIT, 3L, 2L, "Fès", 34.0181, -5.0078, "Oujda", 34.6814, -1.9086,
                400, "EXPRESS", null, now.plus(Duration.ofMinutes(20)), null, false, now);
        try (KafkaProducer<String, Object> producer = new KafkaProducer<>(Map.of(
                ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, kafka.getBootstrapServers(),
                ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class,
                ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, JsonSerializer.class,
                JsonSerializer.ADD_TYPE_INFO_HEADERS, false))) {
            producer.send(new ProducerRecord<>(Topics.SHIPMENT_EVENTS, "7", inTransit)).get();
        }
        await().atMost(Duration.ofSeconds(60)).ignoreExceptions().until(() -> tracking.shipment(7L).isPresent());

        // Boîtier GPS du véhicule 3 : position à Taza (≈ 220 km d'Oujda par la route) à 75 km/h.
        MqttClient gps = new MqttClient("tcp://" + mosquitto.getHost() + ":" + mosquitto.getMappedPort(1883), "gps-3", new MemoryPersistence());
        gps.connect();
        String payload = "{\"vehicleId\":3,\"shipmentId\":7,\"lat\":34.2133,\"lng\":-4.0103,\"speedKmh\":75,\"timestamp\":\"" + Instant.now() + "\"}";
        gps.publish("slg/vehicles/3/gps", new MqttMessage(payload.getBytes(StandardCharsets.UTF_8)));
        gps.publish("slg/vehicles/3/gps", new MqttMessage("pas du JSON".getBytes(StandardCharsets.UTF_8))); // rejeté, sans casser le flux
        gps.disconnect();

        await().atMost(Duration.ofSeconds(60)).until(() -> positions.countByShipmentId(7L) == 1);
        var doc = positions.findByShipmentIdOrderByTimestampAsc(7L).getFirst();
        assertThat(doc.delayRisk()).isTrue();
        assertThat(doc.remainingKm()).isBetween(150.0, 300.0);

        List<String> alerts = new ArrayList<>();
        try (KafkaConsumer<String, String> consumer = new KafkaConsumer<>(Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, kafka.getBootstrapServers(), ConsumerConfig.GROUP_ID_CONFIG, "it-alerts",
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest",
                ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class,
                ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class))) {
            consumer.subscribe(List.of(Topics.TRACKING_ALERTS));
            long end = System.currentTimeMillis() + 20000;
            while (alerts.isEmpty() && System.currentTimeMillis() < end) {
                consumer.poll(Duration.ofMillis(500)).forEach(r -> alerts.add(r.value()));
            }
        }
        assertThat(alerts).hasSize(1);
        assertThat(alerts.getFirst()).contains("\"alertId\":\"delay-7\"").contains("contact@oujda.example.com");

        // Requête interactive (state store) côté répartiteur ; un autre client n'a pas accès.
        mvc.perform(get("/api/tracking/live").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_DISPATCHER"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].trackingNumber").value("SL-2026-000007"))
                .andExpect(jsonPath("$[0].delayRisk").value(true));
        mvc.perform(get("/api/tracking/shipments/7/positions").with(jwt().jwt(j -> j.claim("client_id", 5))
                        .authorities(new SimpleGrantedAuthority("ROLE_CLIENT"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
        mvc.perform(get("/api/tracking/shipments/7/positions").with(jwt().jwt(j -> j.claim("client_id", 6))
                        .authorities(new SimpleGrantedAuthority("ROLE_CLIENT"))))
                .andExpect(status().isForbidden());
    }
}
