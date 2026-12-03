package ma.emsi.smartlogistics.billing;

import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.Metadata;
import io.grpc.stub.MetadataUtils;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import ma.emsi.smartlogistics.billing.domain.InvoiceRepository;
import ma.emsi.smartlogistics.events.ShipmentEvent;
import ma.emsi.smartlogistics.events.ShipmentStatus;
import ma.emsi.smartlogistics.events.Topics;
import ma.emsi.smartlogistics.pricing.grpc.PricingServiceGrpc;
import ma.emsi.smartlogistics.pricing.grpc.QuoteRequest;
import ma.emsi.smartlogistics.pricing.grpc.QuoteResponse;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.kafka.support.serializer.JsonSerializer;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.RabbitMQContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** gRPC réel (canal réseau vers le serveur Netty), Kafka, RabbitMQ et PostgreSQL réels (Testcontainers). */
@SpringBootTest(properties = {"spring.cloud.config.enabled=false", "eureka.client.enabled=false",
        "app.security.jwk-set-uri=http://localhost:1/certs"})
@AutoConfigureMockMvc
@Testcontainers
class BillingFlowIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");
    @Container
    @ServiceConnection
    static KafkaContainer kafka = new KafkaContainer("apache/kafka:4.1.0");
    @Container
    @ServiceConnection
    static RabbitMQContainer rabbit = new RabbitMQContainer("rabbitmq:4.1-management-alpine");

    static final int GRPC_PORT = freePort();

    @DynamicPropertySource
    static void grpc(DynamicPropertyRegistry r) {
        r.add("spring.grpc.server.port", () -> GRPC_PORT);
    }

    /** Décodeur simulé : le jeton « jeton-de-test » est accepté (Keycloak n'est pas démarré dans ce test). */
    @MockitoBean
    JwtDecoder jwtDecoder;

    @Autowired
    MockMvc mvc;
    @Autowired
    InvoiceRepository invoices;
    @Autowired
    RabbitAdmin rabbitAdmin;
    @Autowired
    RabbitTemplate rabbitTemplate;

    private static SimpleGrantedAuthority role(String r) {
        return new SimpleGrantedAuthority("ROLE_" + r);
    }

    private static int freePort() {
        try (ServerSocket s = new ServerSocket(0)) {
            return s.getLocalPort();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static QuoteResponse quote(double km, double kg, String level) {
        return quote(km, kg, level, "jeton-de-test");
    }

    private static QuoteResponse quote(double km, double kg, String level, String token) {
        ManagedChannel channel = ManagedChannelBuilder.forAddress("localhost", GRPC_PORT).usePlaintext().build();
        try {
            Metadata headers = new Metadata();
            if (token != null) {
                headers.put(Metadata.Key.of("authorization", Metadata.ASCII_STRING_MARSHALLER), "Bearer " + token);
            }
            return PricingServiceGrpc.newBlockingStub(channel)
                    .withInterceptors(MetadataUtils.newAttachHeadersInterceptor(headers)).quote(QuoteRequest.newBuilder().setDistanceKm(km).setWeightKg(kg)
                    .setServiceLevel(level).setOriginCity("Tanger").setDestinationCity("Tétouan").build());
        } finally {
            channel.shutdownNow();
        }
    }

    @Test
    void grpcQuoteUsesTheActiveTariffAndFollowsItsChanges() throws Exception {
        when(jwtDecoder.decode("jeton-de-test")).thenReturn(Jwt.withTokenValue("jeton-de-test").header("alg", "RS256")
                .subject("shipment-service").claim("preferred_username", "dispatcher").issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(300)).build());

        // Sans jeton : refusé par la sécurité gRPC (Spring Security sur le serveur Netty).
        assertThatThrownBy(() -> quote(100, 50, "STANDARD", null))
                .isInstanceOfSatisfying(StatusRuntimeException.class,
                        e -> assertThat(e.getStatus().getCode()).isEqualTo(Status.Code.UNAUTHENTICATED));

        QuoteResponse r = quote(100, 50, "STANDARD");
        assertThat(r.getTotalHt()).isEqualTo(370.0);
        assertThat(r.getTotalTtc()).isEqualTo(444.0);
        assertThat(r.getTariffVersion()).isEqualTo("T-2026-01");

        assertThatThrownBy(() -> quote(0, 50, "STANDARD"))
                .isInstanceOfSatisfying(StatusRuntimeException.class,
                        e -> assertThat(e.getStatus().getCode()).isEqualTo(Status.Code.INVALID_ARGUMENT));

        mvc.perform(put("/api/billing/tariff").with(jwt().authorities(role("ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"baseFee\":100,\"perKm\":3,\"perKmLong\":2.5,\"perKg\":1,\"expressSurchargePct\":50,\"tvaRate\":0.2}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(org.hamcrest.Matchers.startsWith("T-")));
        QuoteResponse after = quote(100, 50, "STANDARD");
        assertThat(after.getTotalHt()).isEqualTo(450.0); // 100 + 300 + 50
        assertThat(after.getTariffVersion()).isNotEqualTo("T-2026-01");

        mvc.perform(put("/api/billing/tariff").with(jwt().authorities(role("DISPATCHER")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"baseFee\":1,\"perKm\":1,\"perKmLong\":1,\"perKg\":1,\"expressSurchargePct\":1,\"tvaRate\":0.2}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void deliveredShipmentProducesOneInvoiceAndANotification() throws Exception {
        Queue q = new Queue("test.billing.notifications", false, false, true);
        rabbitAdmin.declareQueue(q);
        rabbitAdmin.declareBinding(BindingBuilder.bind(q).to(new TopicExchange(Topics.NOTIFICATIONS_EXCHANGE)).with("invoice.#"));

        ShipmentEvent delivered = new ShipmentEvent(UUID.randomUUID().toString(), ShipmentEvent.STATUS_CHANGED, 42L, "SL-2026-000042",
                7L, "Rif Logistique", "compta@rif.example.com", ShipmentStatus.DELIVERED, 3L, 2L, "Tanger", 35.76, -5.83,
                "Nador", 35.17, -2.93, 120, "STANDARD", new BigDecimal("1200.00"), Instant.now().minusSeconds(3600),
                Instant.now(), false, Instant.now());
        try (KafkaProducer<String, Object> producer = new KafkaProducer<>(Map.of(
                ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, kafka.getBootstrapServers(),
                ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class,
                ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, JsonSerializer.class,
                JsonSerializer.ADD_TYPE_INFO_HEADERS, false))) {
            producer.send(new ProducerRecord<>(Topics.SHIPMENT_EVENTS, "42", delivered)).get();
            producer.send(new ProducerRecord<>(Topics.SHIPMENT_EVENTS, "42", delivered)).get(); // rejeu : pas de doublon
        }

        await().atMost(Duration.ofSeconds(30)).until(() -> invoices.existsByShipmentId(42L));
        Thread.sleep(1500);
        assertThat(invoices.count()).isEqualTo(1);
        var invoice = invoices.findAll().getFirst();
        assertThat(invoice.getNumber()).startsWith("FAC-");
        assertThat(invoice.getAmountHt()).isEqualByComparingTo("1000.00");
        assertThat(invoice.getTva()).isEqualByComparingTo("200.00");

        Message m = rabbitTemplate.receive("test.billing.notifications", 10000);
        assertThat(m).isNotNull();
        assertThat(new String(m.getBody(), StandardCharsets.UTF_8)).contains(invoice.getNumber()).contains("compta@rif.example.com");

        // Le client 7 voit sa facture et la télécharge en PDF ; le client 8 ne la voit pas.
        mvc.perform(get("/api/billing/invoices").with(jwt().jwt(j -> j.claim("client_id", 7)).authorities(role("CLIENT"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].route").value("Tanger → Nador"));
        mvc.perform(get("/api/billing/invoices").with(jwt().jwt(j -> j.claim("client_id", 8)).authorities(role("CLIENT"))))
                .andExpect(jsonPath("$.content.length()").value(0));
        mvc.perform(get("/api/billing/invoices/" + invoice.getId() + "/pdf").with(jwt().jwt(j -> j.claim("client_id", 7)).authorities(role("CLIENT"))))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString(invoice.getNumber() + ".pdf")))
                .andExpect(result -> assertThat(new String(result.getResponse().getContentAsByteArray(), 0, 5)).isEqualTo("%PDF-"));
        mvc.perform(get("/api/billing/invoices/" + invoice.getId()).with(jwt().jwt(j -> j.claim("client_id", 8)).authorities(role("CLIENT"))))
                .andExpect(status().isForbidden());
    }
}
