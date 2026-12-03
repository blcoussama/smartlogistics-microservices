package ma.emsi.smartlogistics.tracking.live;

import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface PositionRepository extends MongoRepository<PositionDocument, String> {

    List<PositionDocument> findByShipmentIdOrderByTimestampAsc(Long shipmentId);

    long countByShipmentId(Long shipmentId);
}
