package ma.emsi.smartlogistics.simulator;

import ma.emsi.smartlogistics.events.ShipmentEvent;
import ma.emsi.smartlogistics.events.Topics;
import org.apache.kafka.common.TopicPartition;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.listener.AbstractConsumerSeekAware;
import org.springframework.stereotype.Component;

import java.util.Map;

/** Relit le topic depuis le début à chaque démarrage : les trajets en cours sont reconstruits (état en mémoire). */
@Component
public class ShipmentEventsListener extends AbstractConsumerSeekAware {

    private final TripRegistry trips;

    public ShipmentEventsListener(TripRegistry trips) {
        this.trips = trips;
    }

    @Override
    public void onPartitionsAssigned(Map<TopicPartition, Long> assignments, ConsumerSeekCallback callback) {
        super.onPartitionsAssigned(assignments, callback);
        callback.seekToBeginning(assignments.keySet());
    }

    @KafkaListener(topics = Topics.SHIPMENT_EVENTS, groupId = "vehicle-simulator")
    public void on(ShipmentEvent event) {
        trips.on(event);
    }
}
