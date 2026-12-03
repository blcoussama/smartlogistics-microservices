package ma.emsi.smartlogistics.tracking.live;

import ma.emsi.smartlogistics.events.Topics;
import ma.emsi.smartlogistics.tracking.streams.LiveStatus;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;

/** Chaque position enrichie : archivée dans MongoDB puis poussée aux navigateurs abonnés (STOMP sur WebSocket). */
@Component
public class LiveStatusListener {

    private final PositionRepository positions;
    private final SimpMessagingTemplate websocket;

    public LiveStatusListener(PositionRepository positions, SimpMessagingTemplate websocket) {
        this.positions = positions;
        this.websocket = websocket;
    }

    @KafkaListener(topics = Topics.TRACKING_LIVE, groupId = "tracking-live")
    public void onLive(LiveStatus s) {
        positions.save(new PositionDocument(null, s.shipmentId(), s.trackingNumber(), s.vehicleId(), s.lat(), s.lng(),
                s.speedKmh(), s.remainingKm(), s.estimatedArrival(), s.delayMinutes(), s.delayRisk(), s.timestamp()));
        LiveView view = LiveView.of(s);
        websocket.convertAndSend("/topic/live", view);
        websocket.convertAndSend("/topic/shipments/" + s.shipmentId(), view);
    }
}
