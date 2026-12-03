package ma.emsi.smartlogistics.notification;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import ma.emsi.smartlogistics.events.NotificationMessage;
import ma.emsi.smartlogistics.events.Topics;
import ma.emsi.smartlogistics.events.TrackingAlert;
import ma.emsi.smartlogistics.notification.domain.Notification;
import ma.emsi.smartlogistics.notification.domain.NotificationRepository;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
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
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.RabbitMQContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** RabbitMQ, Kafka, PostgreSQL et un vrai serveur SMTP de test (Mailpit) : on vérifie l'e-mail reçu par son API. */
@SpringBootTest(properties = {"spring.cloud.config.enabled=false", "eureka.client.enabled=false",
        "app.security.jwk-set-uri=http://localhost:1/certs"})
@AutoConfigureMockMvc
@Testcontainers
class NotificationFlowIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");
    @Container
    static RabbitMQContainer rabbit = new RabbitMQContainer("rabbitmq:4.1-management-alpine");
    @Container
    static KafkaContainer kafka = new KafkaContainer("apache/kafka:4.1.0");
    @Container
    static GenericContainer<?> mailpit = new GenericContainer<>("axllent/mailpit:v1.34").withExposedPorts(1025, 8025);

    @DynamicPropertySource
    static void brokers(DynamicPropertyRegistry r) {
        r.add("spring.rabbitmq.host", rabbit::getHost);
        r.add("spring.rabbitmq.port", rabbit::getAmqpPort);
        r.add("spring.rabbitmq.username", rabbit::getAdminUsername);
        r.add("spring.rabbitmq.password", rabbit::getAdminPassword);
        r.add("spring.kafka.bootstrap-servers", kafka::getBootstrapServers);
        r.add("spring.cloud.stream.kafka.binder.brokers", kafka::getBootstrapServers);
        r.add("spring.mail.host", mailpit::getHost);
        r.add("spring.mail.port", () -> mailpit.getMappedPort(1025));
    }

    @Autowired
    MockMvc mvc;
    @Autowired
    NotificationRepository repository;
    @Autowired
    ObjectMapper json;

    private static RabbitTemplate producer() {
        CachingConnectionFactory cf = new CachingConnectionFactory(rabbit.getHost(), rabbit.getAmqpPort());
        cf.setUsername(rabbit.getAdminUsername());
        cf.setPassword(rabbit.getAdminPassword());
        RabbitTemplate t = new RabbitTemplate(cf);
        t.setMessageConverter(new Jackson2JsonMessageConverter()); // comme shipment-service et billing-service
        return t;
    }

    private JsonNode mailpitMessages() throws Exception {
        HttpResponse<String> r = HttpClient.newHttpClient().send(HttpRequest.newBuilder(
                URI.create("http://" + mailpit.getHost() + ":" + mailpit.getMappedPort(8025) + "/api/v1/messages")).build(),
                HttpResponse.BodyHandlers.ofString());
        return json.readTree(r.body());
    }

    @Test
    void rabbitMessageBecomesARealEmail() throws Exception {
        String id = UUID.randomUUID().toString();
        producer().convertAndSend(Topics.NOTIFICATIONS_EXCHANGE, "shipment.created", new NotificationMessage(id,
                "SHIPMENT_CREATED", "contact@atlas.example.com", "Expédition SL-2026-000001 : enregistrée",
                "Bonjour Atlas Textiles,\n\nVotre expédition a bien été enregistrée.", 1L, "SL-2026-000001", Instant.now()));

        await().atMost(Duration.ofSeconds(30)).until(() -> repository.existsByMessageId(id));
        await().atMost(Duration.ofSeconds(10)).until(() -> mailpitMessages().path("total").asInt() >= 1);
        JsonNode mail = mailpitMessages().path("messages").get(0);
        assertThat(mail.path("Subject").asText()).isEqualTo("Expédition SL-2026-000001 : enregistrée");
        assertThat(mail.path("To").get(0).path("Address").asText()).isEqualTo("contact@atlas.example.com");

        // Un client ne voit que ses notifications (claim email du jeton).
        mvc.perform(get("/api/notifications").with(jwt().jwt(j -> j.claim("email", "contact@atlas.example.com").claim("email_verified", true))
                        .authorities(new SimpleGrantedAuthority("ROLE_CLIENT"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].status").value("SENT"))
                .andExpect(jsonPath("$.content[0].trackingNumber").value("SL-2026-000001"));
        mvc.perform(get("/api/notifications").with(jwt().jwt(j -> j.claim("email", "autre@example.com").claim("email_verified", true))
                        .authorities(new SimpleGrantedAuthority("ROLE_CLIENT"))))
                .andExpect(jsonPath("$.content.length()").value(0));
        // Adresse non vérifiée (par exemple modifiée par l'utilisateur) : refus, pour ne pas lire les e-mails d'un autre client.
        mvc.perform(get("/api/notifications").with(jwt().jwt(j -> j.claim("email", "contact@atlas.example.com").claim("email_verified", false))
                        .authorities(new SimpleGrantedAuthority("ROLE_CLIENT"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void kafkaDelayAlertIsNotified() throws Exception {
        TrackingAlert alert = new TrackingAlert(UUID.randomUUID().toString(), TrackingAlert.DELAY_RISK, 9L, "SL-2026-000009", 4L,
                "logistique@souss.example.com", 182.4, Instant.now().plusSeconds(4 * 3600), Instant.now().plusSeconds(3600),
                180, Instant.now());
        try (KafkaProducer<String, Object> p = new KafkaProducer<>(Map.of(
                ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, kafka.getBootstrapServers(),
                ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class,
                ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, JsonSerializer.class,
                JsonSerializer.ADD_TYPE_INFO_HEADERS, false))) {
            p.send(new ProducerRecord<>(Topics.TRACKING_ALERTS, "9", alert)).get();
        }
        await().atMost(Duration.ofSeconds(45)).until(() -> repository.existsByMessageId("alert-" + alert.alertId()));
        Notification n = repository.findAll().stream().filter(x -> x.getMessageId().equals("alert-" + alert.alertId())).findFirst().orElseThrow();
        assertThat(n.getCategory()).isEqualTo("DELAY_RISK");
        assertThat(n.getStatus()).isEqualTo(Notification.Status.SENT);
        assertThat(n.getBody()).contains("182 km").contains("180 minutes");
    }

    @Test
    void invalidMessageEndsInTheDeadLetterQueue() throws Exception {
        RabbitTemplate t = producer();
        t.convertAndSend(Topics.NOTIFICATIONS_EXCHANGE, "shipment.created", new NotificationMessage("bad-" + UUID.randomUUID(),
                "SHIPMENT_CREATED", null, "Sans destinataire", "x", 1L, "SL-X", Instant.now()));
        Message dead = null;
        long end = System.currentTimeMillis() + 30000;
        while (dead == null && System.currentTimeMillis() < end) {
            dead = t.receive("notifications.notification-service.dlq", 1000);
        }
        assertThat(dead).isNotNull();
        assertThat(dead.getMessageProperties().getHeaders()).containsKey("x-exception-message");
    }
}
