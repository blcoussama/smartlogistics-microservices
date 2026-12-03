package ma.emsi.smartlogistics.billing.grpc;

import io.grpc.Status;
import io.grpc.stub.StreamObserver;
import ma.emsi.smartlogistics.billing.service.PricingEngine;
import ma.emsi.smartlogistics.billing.service.TariffService;
import ma.emsi.smartlogistics.pricing.grpc.PricingServiceGrpc;
import ma.emsi.smartlogistics.pricing.grpc.QuoteRequest;
import ma.emsi.smartlogistics.pricing.grpc.QuoteResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Implémentation serveur du contrat {@code pricing.proto} : Spring gRPC l'enregistre sur le serveur Netty (port 9090).
 * Appelé par shipment-service à chaque devis et à chaque création d'expédition (réseau interne uniquement).
 */
@Service
public class PricingGrpcService extends PricingServiceGrpc.PricingServiceImplBase {

    private static final Logger log = LoggerFactory.getLogger(PricingGrpcService.class);

    private final TariffService tariffs;

    public PricingGrpcService(TariffService tariffs) {
        this.tariffs = tariffs;
    }

    @Override
    public void quote(QuoteRequest request, StreamObserver<QuoteResponse> responseObserver) {
        if (request.getDistanceKm() <= 0 || request.getWeightKg() <= 0) {
            responseObserver.onError(Status.INVALID_ARGUMENT
                    .withDescription("distance_km et weight_kg doivent être strictement positifs").asRuntimeException());
            return;
        }
        PricingEngine.Breakdown b = PricingEngine.quote(tariffs.current(), request.getDistanceKm(), request.getWeightKg(),
                request.getServiceLevel());
        log.info("gRPC Quote {} → {} : {} km, {} kg, {} = {} MAD TTC ({})", request.getOriginCity(), request.getDestinationCity(),
                request.getDistanceKm(), request.getWeightKg(), request.getServiceLevel(), b.totalTtc(), b.tariffVersion());
        responseObserver.onNext(QuoteResponse.newBuilder()
                .setBasePrice(b.baseFee().doubleValue())
                .setDistanceCost(b.distanceCost().doubleValue())
                .setWeightCost(b.weightCost().doubleValue())
                .setServiceSurcharge(b.serviceSurcharge().doubleValue())
                .setTotalHt(b.totalHt().doubleValue())
                .setTva(b.tva().doubleValue())
                .setTotalTtc(b.totalTtc().doubleValue())
                .setCurrency("MAD")
                .setTariffVersion(b.tariffVersion())
                .build());
        responseObserver.onCompleted();
    }
}
