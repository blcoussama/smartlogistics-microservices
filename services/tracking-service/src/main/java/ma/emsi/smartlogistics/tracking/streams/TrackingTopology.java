package ma.emsi.smartlogistics.tracking.streams;

import ma.emsi.smartlogistics.events.PositionEvent;
import ma.emsi.smartlogistics.events.ShipmentEvent;
import ma.emsi.smartlogistics.events.Topics;
import ma.emsi.smartlogistics.events.TrackingAlert;
import org.apache.kafka.common.serialization.Serde;
import org.apache.kafka.common.serialization.Serdes;
import org.apache.kafka.common.utils.Bytes;
import org.apache.kafka.streams.StreamsBuilder;
import org.apache.kafka.streams.kstream.Consumed;
import org.apache.kafka.streams.kstream.Joined;
import org.apache.kafka.streams.kstream.KStream;
import org.apache.kafka.streams.kstream.KTable;
import org.apache.kafka.streams.kstream.Materialized;
import org.apache.kafka.streams.kstream.Named;
import org.apache.kafka.streams.kstream.Produced;
import org.apache.kafka.streams.processor.api.Processor;
import org.apache.kafka.streams.processor.api.ProcessorContext;
import org.apache.kafka.streams.processor.api.Record;
import org.apache.kafka.streams.state.KeyValueStore;
import org.apache.kafka.streams.state.Stores;
import org.springframework.kafka.support.serializer.JsonSerde;

import java.time.Instant;

/**
 * Topologie Kafka Streams du suivi (clé de tous les flux = identifiant d'expédition, topics co-partitionnés à 3) :
 * <pre>
 *  shipment.events ──► KTable « shipments » (dernier état connu de chaque expédition, interrogeable)
 *  tracking.positions ──► join(KTable) ──► LiveStatus (ETA, retard) ──► tracking.live + KTable « live-status »
 *                                             └─ filtre retard ──► 1re alerte par expédition (store « alerted ») ──► tracking.alerts
 * </pre>
 */
public final class TrackingTopology {

    public static final String SHIPMENTS_STORE = "shipments";
    public static final String LIVE_STORE = "live-status";
    public static final String ALERTED_STORE = "alerted-shipments";

    private TrackingTopology() {
    }

    public static <T> Serde<T> json(Class<T> type) {
        JsonSerde<T> serde = new JsonSerde<>(type);
        serde.noTypeInfo().ignoreTypeHeaders();
        return serde;
    }

    public static void build(StreamsBuilder builder) {
        Serde<String> keys = Serdes.String();
        Serde<ShipmentEvent> shipmentSerde = json(ShipmentEvent.class);
        Serde<PositionEvent> positionSerde = json(PositionEvent.class);
        Serde<LiveStatus> liveSerde = json(LiveStatus.class);
        Serde<TrackingAlert> alertSerde = json(TrackingAlert.class);

        KTable<String, ShipmentEvent> shipments = builder.table(Topics.SHIPMENT_EVENTS, Consumed.with(keys, shipmentSerde),
                Materialized.<String, ShipmentEvent, KeyValueStore<Bytes, byte[]>>as(SHIPMENTS_STORE)
                        .withKeySerde(keys).withValueSerde(shipmentSerde));

        KStream<String, PositionEvent> positions = builder.stream(Topics.TRACKING_POSITIONS, Consumed.with(keys, positionSerde));

        KStream<String, LiveStatus> live = positions
                .join(shipments, EtaCalculator::compute, Joined.with(keys, positionSerde, shipmentSerde));

        live.to(Topics.TRACKING_LIVE, Produced.with(keys, liveSerde));
        live.toTable(Named.as("live-table"), Materialized.<String, LiveStatus, KeyValueStore<Bytes, byte[]>>as(LIVE_STORE)
                .withKeySerde(keys).withValueSerde(liveSerde));

        builder.addStateStore(Stores.keyValueStoreBuilder(Stores.persistentKeyValueStore(ALERTED_STORE), keys, Serdes.Long()));
        live.filter((id, status) -> status.delayRisk())
                .process(FirstAlertOnly::new, ALERTED_STORE)
                .to(Topics.TRACKING_ALERTS, Produced.with(keys, alertSerde));
    }

    /** Processor API + state store : une seule alerte par expédition, même si chaque position confirme le retard. */
    static final class FirstAlertOnly implements Processor<String, LiveStatus, String, TrackingAlert> {
        private ProcessorContext<String, TrackingAlert> context;
        private KeyValueStore<String, Long> alerted;

        @Override
        public void init(ProcessorContext<String, TrackingAlert> context) {
            this.context = context;
            this.alerted = context.getStateStore(ALERTED_STORE);
        }

        @Override
        public void process(Record<String, LiveStatus> record) {
            if (alerted.get(record.key()) != null) {
                return;
            }
            LiveStatus s = record.value();
            alerted.put(record.key(), record.timestamp());
            context.forward(record.withValue(new TrackingAlert("delay-" + s.shipmentId(), TrackingAlert.DELAY_RISK, s.shipmentId(),
                    s.trackingNumber(), s.vehicleId(), s.clientEmail(), s.remainingKm(), s.estimatedArrival(),
                    s.plannedDeliveryAt(), s.delayMinutes(), Instant.now())));
        }
    }
}
