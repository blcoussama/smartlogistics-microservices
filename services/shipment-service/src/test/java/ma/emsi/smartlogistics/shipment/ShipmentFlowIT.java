package ma.emsi.smartlogistics.shipment;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import feign.Request;
import feign.RetryableException;
import ma.emsi.smartlogistics.events.ShipmentEvent;
import ma.emsi.smartlogistics.events.Topics;
import ma.emsi.smartlogistics.shipment.client.ClientClient;
import ma.emsi.smartlogistics.shipment.client.FleetClient;
import ma.emsi.smartlogistics.shipment.client.RemoteDtos.ClientInfo;
import ma.emsi.smartlogistics.shipment.client.RemoteDtos.DriverInfo;
import ma.emsi.smartlogistics.shipment.client.RemoteDtos.VehicleInfo;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import java.nio.charset.StandardCharsets;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.RabbitMQContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Scénario complet avec de vrais brokers (Testcontainers : PostgreSQL, Kafka, RabbitMQ). Les services distants
 * (client, flotte) sont simulés au niveau Feign ; le moteur gRPC est volontairement absent pour prouver le repli.
 */
@SpringBootTest(properties = {"spring.cloud.config.enabled=false", "eureka.client.enabled=false",
        "app.security.jwk-set-uri=http://localhost:1/certs", "BILLING_GRPC_PORT=1"})
@AutoConfigureMockMvc
@Testcontainers
class ShipmentFlowIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");
    @Container
    @ServiceConnection
    static KafkaContainer kafka = new KafkaContainer("apache/kafka:4.1.0");
    @Container
    @ServiceConnection
    static RabbitMQContainer rabbit = new RabbitMQContainer("rabbitmq:4.1-management-alpine");

    static final String TEST_QUEUE = "test.notifications";

    @MockitoBean
    ClientClient clientClient;
    @MockitoBean
    FleetClient fleetClient;

    @Autowired
    MockMvc mvc;
    @Autowired
    RabbitTemplate rabbitTemplate;
    @Autowired
    RabbitAdmin rabbitAdmin;
    @Autowired
    ObjectMapper json;
    @Autowired
    CircuitBreakerRegistry circuitBreakers;

    /** Chaque scénario part d'un circuit fermé (l'état d'un circuit breaker dure le temps du contexte Spring). */
    @BeforeEach
    void closeCircuits() {
        circuitBreakers.getAllCircuitBreakers().forEach(CircuitBreaker::reset);
    }


    private static SimpleGrantedAuthority role(String r) {
        return new SimpleGrantedAuthority("ROLE_" + r);
    }

    @Test
    void createAssignAndPublishEvents() throws Exception {
        Queue q = new Queue(TEST_QUEUE, false, false, true);
        rabbitAdmin.declareQueue(q);
        rabbitAdmin.declareBinding(BindingBuilder.bind(q).to(new TopicExchange(Topics.NOTIFICATIONS_EXCHANGE)).with("shipment.#"));

        when(clientClient.get(1L)).thenReturn(new ClientInfo(1L, "CL-0001", "Atlas Textiles", "contact@atlas.example.com", true, true));
        when(fleetClient.vehicle(3L)).thenReturn(new VehicleInfo(3L, "34567-D-8", "TRUCK", 7500, "AVAILABLE", null));
        when(fleetClient.driver(2L)).thenReturn(new DriverInfo(2L, "Hicham Bennani", "AVAILABLE", null));

        String created = mvc.perform(post("/api/shipments").with(jwt().authorities(role("DISPATCHER")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"clientId\":1,\"originCity\":\"TANGER\",\"destinationCity\":\"CASABLANCA\",\"weightKg\":250,\"serviceLevel\":\"STANDARD\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("CREATED"))
                .andExpect(jsonPath("$.clientVerified").value(true))
                .andExpect(jsonPath("$.pricingSource").value("ESTIMATION_LOCALE"))
                .andReturn().getResponse().getContentAsString();
        JsonNode shipment = json.readTree(created);
        long id = shipment.get("id").asLong();
        assertThat(shipment.get("trackingNumber").asText()).startsWith("SL-");

        mvc.perform(post("/api/shipments/" + id + "/assign").with(jwt().authorities(role("DISPATCHER")))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"vehicleId\":3,\"driverId\":2}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ASSIGNED"))
                .andExpect(jsonPath("$.vehicleId").value(3));

        // Kafka : les deux faits métier sont publiés, dans l'ordre, avec la clé = l'expédition.
        List<String> types = new ArrayList<>();
        try (KafkaConsumer<String, String> consumer = new KafkaConsumer<>(consumerProps())) {
            consumer.subscribe(List.of(Topics.SHIPMENT_EVENTS));
            long end = System.currentTimeMillis() + 20000;
            while (types.size() < 2 && System.currentTimeMillis() < end) {
                consumer.poll(Duration.ofMillis(500)).forEach(r -> {
                    try {
                        ShipmentEvent e = json.readValue(r.value(), ShipmentEvent.class);
                        if (e.shipmentId() == id) {
                            assertThat(r.key()).isEqualTo(String.valueOf(id));
                            types.add(e.type());
                        }
                    } catch (Exception ex) {
                        throw new IllegalStateException(ex);
                    }
                });
            }
        }
        assertThat(types).containsExactly(ShipmentEvent.CREATED, ShipmentEvent.ASSIGNED);

        // RabbitMQ : une notification par changement, routée par l'échange topic.
        Message first = rabbitTemplate.receive(TEST_QUEUE, 10000);
        assertThat(first).isNotNull();
        JsonNode notification = json.readTree(new String(first.getBody(), StandardCharsets.UTF_8));
        assertThat(notification.get("recipientEmail").asText()).isEqualTo("contact@atlas.example.com");
        assertThat(notification.get("subject").asText()).contains("enregistrée");
        assertThat(first.getMessageProperties().getReceivedRoutingKey()).isEqualTo("shipment.created");
    }

    @Test
    void clientServiceDownTriggersRetryThenFallback() throws Exception {
        when(clientClient.get(5L)).thenThrow(new RetryableException(503, "connexion refusée", Request.HttpMethod.GET,
                (Long) null, Request.create(Request.HttpMethod.GET, "/api/clients/5", Map.of(), null, null, null)));

        mvc.perform(post("/api/shipments").with(jwt().authorities(role("ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"clientId\":5,\"originCity\":\"FES\",\"destinationCity\":\"RABAT\",\"weightKg\":40,\"serviceLevel\":\"EXPRESS\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.clientVerified").value(false))
                .andExpect(jsonPath("$.clientName").value("Client n° 5 (non vérifié)"));
        verify(clientClient, times(3)).get(5L);
    }

    @Test
    void circuitOpensAfterRepeatedFailures() throws Exception {
        when(clientClient.get(6L)).thenThrow(new RetryableException(503, "connexion refusée", Request.HttpMethod.GET,
                (Long) null, Request.create(Request.HttpMethod.GET, "/api/clients/6", Map.of(), null, null, null)));
        String body = "{\"clientId\":6,\"originCity\":\"TETOUAN\",\"destinationCity\":\"NADOR\",\"weightKg\":12,\"serviceLevel\":\"STANDARD\"}";

        // 1re requête : 3 essais en échec (3 appels < minimum de 4 : le circuit reste fermé).
        // 2e requête : 4e échec → taux d'échec 100 % → circuit OUVERT ; l'essai suivant est refusé sans appel réseau.
        for (int i = 0; i < 2; i++) {
            mvc.perform(post("/api/shipments").with(jwt().authorities(role("ADMIN")))
                            .contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.clientVerified").value(false));
        }
        verify(clientClient, times(4)).get(6L);
        assertThat(circuitBreakers.circuitBreaker("clientService").getState()).isEqualTo(CircuitBreaker.State.OPEN);
    }

    @Test
    void unavailableVehicleIsRefused() throws Exception {
        when(clientClient.get(anyLong())).thenReturn(new ClientInfo(2L, "CL-0002", "Fès Céramiques", "c@example.com", true, true));
        when(fleetClient.vehicle(1L)).thenReturn(new VehicleInfo(1L, "12345-A-1", "VAN", 1500, "MAINTENANCE", null));
        when(fleetClient.driver(1L)).thenReturn(new DriverInfo(1L, "Rachid Amrani", "AVAILABLE", null));

        String created = mvc.perform(post("/api/shipments").with(jwt().authorities(role("DISPATCHER")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"clientId\":2,\"originCity\":\"FES\",\"destinationCity\":\"OUJDA\",\"weightKg\":100,\"serviceLevel\":\"STANDARD\"}"))
                .andReturn().getResponse().getContentAsString();
        long id = json.readTree(created).get("id").asLong();

        mvc.perform(post("/api/shipments/" + id + "/assign").with(jwt().authorities(role("DISPATCHER")))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"vehicleId\":1,\"driverId\":1}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("n'est pas disponible")));
    }

    @Test
    void graphQlSearchFiltersByStatus() throws Exception {
        when(clientClient.get(anyLong())).thenReturn(new ClientInfo(3L, "CL-0003", "Agadir Agrumes", "a@example.com", true, true));
        mvc.perform(post("/api/shipments").with(jwt().authorities(role("DISPATCHER")))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"clientId\":3,\"originCity\":\"AGADIR\",\"destinationCity\":\"MARRAKECH\",\"weightKg\":800,\"serviceLevel\":\"STANDARD\"}"))
                .andExpect(status().isCreated());

        String query = "{\"query\":\"{ shipments(filter:{status: CREATED, originCity:\\\"Agadir\\\"}) { totalElements content { trackingNumber clientName destination { label } history { status } } } }\"}";
        mvc.perform(post("/graphql").with(jwt().authorities(role("DISPATCHER")))
                        .contentType(MediaType.APPLICATION_JSON).content(query))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.shipments.totalElements").value(1))
                .andExpect(jsonPath("$.data.shipments.content[0].destination.label").value("Marrakech"))
                .andExpect(jsonPath("$.data.shipments.content[0].history[0].status").value("CREATED"));
    }

    private static Map<String, Object> consumerProps() {
        Map<String, Object> p = new HashMap<>();
        p.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, kafka.getBootstrapServers());
        p.put(ConsumerConfig.GROUP_ID_CONFIG, "it-" + System.nanoTime());
        p.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        p.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        p.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        return p;
    }
}
