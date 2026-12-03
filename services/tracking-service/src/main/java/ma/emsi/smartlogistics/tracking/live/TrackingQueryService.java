package ma.emsi.smartlogistics.tracking.live;

import ma.emsi.smartlogistics.events.ShipmentEvent;
import ma.emsi.smartlogistics.events.ShipmentStatus;
import ma.emsi.smartlogistics.tracking.streams.LiveStatus;
import ma.emsi.smartlogistics.tracking.streams.TrackingTopology;
import ma.emsi.smartlogistics.starter.ResourceNotFoundException;
import ma.emsi.smartlogistics.starter.ServiceUnavailableException;
import org.apache.kafka.streams.KafkaStreams;
import org.apache.kafka.streams.StoreQueryParameters;
import org.apache.kafka.streams.state.KeyValueIterator;
import org.apache.kafka.streams.state.QueryableStoreTypes;
import org.apache.kafka.streams.state.ReadOnlyKeyValueStore;
import org.springframework.kafka.config.StreamsBuilderFactoryBean;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Requêtes interactives Kafka Streams : l'état courant est lu directement dans les state stores locaux (RocksDB),
 * sans base de données intermédiaire. (Une seule instance ici ; à plusieurs, il faudrait router la requête vers
 * l'instance propriétaire de la partition — limite documentée.)
 */
@Service
public class TrackingQueryService {

    private final StreamsBuilderFactoryBean streams;
    private final PositionRepository positions;

    public TrackingQueryService(StreamsBuilderFactoryBean streams, PositionRepository positions) {
        this.streams = streams;
        this.positions = positions;
    }

    private <V> ReadOnlyKeyValueStore<String, V> store(String name) {
        KafkaStreams ks = streams.getKafkaStreams();
        if (ks == null || ks.state() != KafkaStreams.State.RUNNING) {
            throw new ServiceUnavailableException("Le moteur de suivi démarre, réessayez dans quelques secondes");
        }
        return ks.store(StoreQueryParameters.fromNameAndType(name, QueryableStoreTypes.keyValueStore()));
    }

    public Optional<LiveStatus> live(Long shipmentId) {
        return Optional.ofNullable(this.<LiveStatus>store(TrackingTopology.LIVE_STORE).get(String.valueOf(shipmentId)));
    }

    public Optional<ShipmentEvent> shipment(Long shipmentId) {
        return Optional.ofNullable(this.<ShipmentEvent>store(TrackingTopology.SHIPMENTS_STORE).get(String.valueOf(shipmentId)));
    }

    /** Expéditions en route avec leur dernière position (carte du répartiteur). */
    public List<LiveStatus> activeShipments() {
        List<LiveStatus> result = new ArrayList<>();
        ReadOnlyKeyValueStore<String, LiveStatus> live = store(TrackingTopology.LIVE_STORE);
        ReadOnlyKeyValueStore<String, ShipmentEvent> shipments = store(TrackingTopology.SHIPMENTS_STORE);
        try (KeyValueIterator<String, LiveStatus> it = live.all()) {
            it.forEachRemaining(kv -> {
                ShipmentEvent current = shipments.get(kv.key);
                if (current != null && (current.status() == ShipmentStatus.PICKED_UP || current.status() == ShipmentStatus.IN_TRANSIT)) {
                    result.add(kv.value);
                }
            });
        }
        return result;
    }

    public List<PositionDocument> history(Long shipmentId) {
        return positions.findByShipmentIdOrderByTimestampAsc(shipmentId);
    }

    /** Droit de voir une expédition : répartiteur/admin, le client propriétaire, ou le chauffeur affecté. */
    public boolean canSee(Authentication auth, Long shipmentId) {
        if (auth == null) {
            return false;
        }
        if (has(auth, "ROLE_ADMIN") || has(auth, "ROLE_DISPATCHER")) {
            return true;
        }
        ShipmentEvent s = shipment(shipmentId).orElseThrow(() -> new ResourceNotFoundException("Expédition suivie", shipmentId));
        if (auth instanceof JwtAuthenticationToken jwt) {
            Object client = jwt.getToken().getClaims().get("client_id");
            Object driver = jwt.getToken().getClaims().get("driver_id");
            return (has(auth, "ROLE_CLIENT") && client != null && String.valueOf(s.clientId()).equals(String.valueOf(client)))
                    || (has(auth, "ROLE_DRIVER") && driver != null && String.valueOf(s.driverId()).equals(String.valueOf(driver)));
        }
        return false;
    }

    static boolean has(Authentication auth, String authority) {
        return auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals(authority));
    }
}
