package ma.emsi.smartlogistics.tracking;

import ma.emsi.smartlogistics.events.PositionEvent;
import ma.emsi.smartlogistics.events.ShipmentEvent;
import ma.emsi.smartlogistics.events.ShipmentStatus;
import ma.emsi.smartlogistics.events.Topics;
import ma.emsi.smartlogistics.events.TrackingAlert;
import ma.emsi.smartlogistics.tracking.streams.LiveStatus;
import ma.emsi.smartlogistics.tracking.streams.TrackingTopology;
import org.apache.kafka.common.serialization.Serdes;
import org.apache.kafka.streams.StreamsBuilder;
import org.apache.kafka.streams.StreamsConfig;
import org.apache.kafka.streams.TestInputTopic;
import org.apache.kafka.streams.TestOutputTopic;
import org.apache.kafka.streams.TopologyTestDriver;
import org.apache.kafka.streams.state.KeyValueStore;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;

/** La topologie entière, sans broker (TopologyTestDriver de kafka-streams-test-utils). */
class TrackingTopologyTest {

    private TopologyTestDriver driver;
    private TestInputTopic<String, ShipmentEvent> shipments;
    private TestInputTopic<String, PositionEvent> positions;
    private TestOutputTopic<String, LiveStatus> live;
    private TestOutputTopic<String, TrackingAlert> alerts;

    @BeforeEach
    void setUp() {
        StreamsBuilder builder = new StreamsBuilder();
        TrackingTopology.build(builder);
        Properties props = new Properties();
        props.put(StreamsConfig.APPLICATION_ID_CONFIG, "test-tracking");
        props.put(StreamsConfig.BOOTSTRAP_SERVERS_CONFIG, "dummy:9092");
        props.put(StreamsConfig.STATE_DIR_CONFIG, System.getProperty("java.io.tmpdir") + "/streams-test-" + System.nanoTime());
        driver = new TopologyTestDriver(builder.build(), props);
        shipments = driver.createInputTopic(Topics.SHIPMENT_EVENTS, Serdes.String().serializer(),
                TrackingTopology.json(ShipmentEvent.class).serializer());
        positions = driver.createInputTopic(Topics.TRACKING_POSITIONS, Serdes.String().serializer(),
                TrackingTopology.json(PositionEvent.class).serializer());
        live = driver.createOutputTopic(Topics.TRACKING_LIVE, Serdes.String().deserializer(),
                TrackingTopology.json(LiveStatus.class).deserializer());
        alerts = driver.createOutputTopic(Topics.TRACKING_ALERTS, Serdes.String().deserializer(),
                TrackingTopology.json(TrackingAlert.class).deserializer());
    }

    @AfterEach
    void tearDown() {
        driver.close();
    }

    @Test
    void positionsAreEnrichedAndOneAlertIsRaisedPerShipment() {
        Instant now = Instant.now();
        shipments.pipeInput("1", EtaCalculatorTest.shipment(ShipmentStatus.IN_TRANSIT, now.plus(Duration.ofMinutes(30))));

        positions.pipeInput("1", new PositionEvent(3L, 1L, 34.0209, -6.8416, 80, now));
        positions.pipeInput("1", new PositionEvent(3L, 1L, 33.95, -6.95, 82, now.plusSeconds(60)));
        positions.pipeInput("99", new PositionEvent(4L, 99L, 34.0, -6.8, 80, now)); // expédition inconnue : ignorée

        assertThat(live.readValuesToList()).hasSize(2).allSatisfy(s -> {
            assertThat(s.trackingNumber()).isEqualTo("SL-2026-000001");
            assertThat(s.delayRisk()).isTrue();
        });
        var raised = alerts.readValuesToList();
        assertThat(raised).hasSize(1);
        assertThat(raised.getFirst().alertId()).isEqualTo("delay-1");
        assertThat(raised.getFirst().clientEmail()).isEqualTo("a@example.com");

        KeyValueStore<String, LiveStatus> store = driver.getKeyValueStore(TrackingTopology.LIVE_STORE);
        assertThat(store.get("1").lat()).isEqualTo(33.95);
    }

    @Test
    void onTimeShipmentRaisesNoAlert() {
        Instant now = Instant.now();
        shipments.pipeInput("1", EtaCalculatorTest.shipment(ShipmentStatus.IN_TRANSIT, now.plus(Duration.ofHours(5))));
        positions.pipeInput("1", new PositionEvent(3L, 1L, 34.0209, -6.8416, 80, now));
        assertThat(live.readValuesToList()).hasSize(1);
        assertThat(alerts.isEmpty()).isTrue();
    }
}
