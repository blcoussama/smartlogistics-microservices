package ma.emsi.smartlogistics.tracking.mqtt;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import ma.emsi.smartlogistics.events.PositionEvent;
import ma.emsi.smartlogistics.events.Topics;
import org.eclipse.paho.client.mqttv3.MqttConnectOptions;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.integration.dsl.IntegrationFlow;
import org.springframework.integration.mqtt.core.DefaultMqttPahoClientFactory;
import org.springframework.integration.mqtt.core.MqttPahoClientFactory;
import org.springframework.integration.mqtt.inbound.MqttPahoMessageDrivenChannelAdapter;
import org.springframework.integration.mqtt.support.DefaultPahoMessageConverter;
import org.springframework.kafka.core.KafkaTemplate;

import java.util.UUID;

/**
 * Passerelle IoT : les boîtiers GPS publient en MQTT (protocole léger des objets connectés) sur
 * {@code slg/vehicles/{id}/gps} ; Spring Integration s'abonne et republie chaque position dans Kafka
 * ({@code tracking.positions}, clé = expédition) où Kafka Streams la traite.
 */
@Configuration
public class MqttBridgeConfig {

    private static final Logger log = LoggerFactory.getLogger(MqttBridgeConfig.class);

    @Bean
    MqttPahoClientFactory mqttClientFactory(@Value("${app.mqtt.url:tcp://localhost:1883}") String url) {
        DefaultMqttPahoClientFactory factory = new DefaultMqttPahoClientFactory();
        MqttConnectOptions options = new MqttConnectOptions();
        options.setServerURIs(new String[]{url});
        options.setAutomaticReconnect(true);
        options.setCleanSession(true);
        options.setConnectionTimeout(10);
        factory.setConnectionOptions(options);
        return factory;
    }

    @Bean
    IntegrationFlow mqttToKafka(MqttPahoClientFactory factory, KafkaTemplate<String, Object> kafka, ObjectMapper json,
                                MeterRegistry meters) {
        MqttPahoMessageDrivenChannelAdapter adapter = new MqttPahoMessageDrivenChannelAdapter(
                "tracking-service-" + UUID.randomUUID().toString().substring(0, 8), factory, Topics.MQTT_GPS_TOPIC);
        adapter.setQos(1);
        adapter.setConverter(new DefaultPahoMessageConverter());
        Counter received = Counter.builder("slg.tracking.mqtt.positions").description("Positions GPS reçues en MQTT").register(meters);
        Counter rejected = Counter.builder("slg.tracking.mqtt.rejected").description("Messages MQTT illisibles").register(meters);
        return IntegrationFlow.from(adapter)
                .handle(message -> {
                    try {
                        PositionEvent p = json.readValue(message.getPayload().toString(), PositionEvent.class);
                        if (p.shipmentId() == null || p.vehicleId() == null || p.timestamp() == null) {
                            throw new IllegalArgumentException("champ manquant");
                        }
                        kafka.send(Topics.TRACKING_POSITIONS, String.valueOf(p.shipmentId()), p);
                        received.increment();
                    } catch (Exception e) {
                        rejected.increment();
                        log.warn("Message MQTT ignoré ({}) : {}", e.getMessage(), message.getPayload());
                    }
                })
                .get();
    }
}
