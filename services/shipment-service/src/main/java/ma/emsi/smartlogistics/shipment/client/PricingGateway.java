package ma.emsi.smartlogistics.shipment.client;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import ma.emsi.smartlogistics.pricing.grpc.PricingServiceGrpc;
import ma.emsi.smartlogistics.pricing.grpc.QuoteRequest;
import ma.emsi.smartlogistics.pricing.grpc.QuoteResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.concurrent.TimeUnit;

/**
 * Tarification par appel gRPC au moteur de billing-service (contrat pricing.proto, protobuf binaire sur HTTP/2).
 * Repli : un tarif provisoire calculé localement, marqué comme tel, pour ne pas bloquer la saisie d'une expédition.
 */
@Component
public class PricingGateway {

    private static final Logger log = LoggerFactory.getLogger(PricingGateway.class);
    private static final BigDecimal TVA = new BigDecimal("0.20");

    public record Quote(BigDecimal totalHt, BigDecimal tva, BigDecimal totalTtc, String source, String tariffVersion) {
    }

    private final PricingServiceGrpc.PricingServiceBlockingStub stub;

    public PricingGateway(PricingServiceGrpc.PricingServiceBlockingStub stub) {
        this.stub = stub;
    }

    @CircuitBreaker(name = "pricingService", fallbackMethod = "localEstimate")
    public Quote quote(double distanceKm, double weightKg, String serviceLevel, String origin, String destination) {
        QuoteResponse r = stub.withDeadlineAfter(2, TimeUnit.SECONDS).quote(QuoteRequest.newBuilder()
                .setDistanceKm(distanceKm).setWeightKg(weightKg).setServiceLevel(serviceLevel)
                .setOriginCity(origin).setDestinationCity(destination).build());
        return new Quote(money(r.getTotalHt()), money(r.getTva()), money(r.getTotalTtc()), "GRPC", r.getTariffVersion());
    }

    Quote localEstimate(double distanceKm, double weightKg, String serviceLevel, String origin, String destination, Throwable t) {
        log.warn("Moteur de tarification gRPC indisponible ({}) : tarif provisoire local", t.toString());
        double ht = 80 + distanceKm * 3.0 + weightKg * 0.8;
        if ("EXPRESS".equals(serviceLevel)) {
            ht *= 1.5;
        }
        BigDecimal totalHt = money(ht);
        BigDecimal tva = totalHt.multiply(TVA).setScale(2, RoundingMode.HALF_UP);
        return new Quote(totalHt, tva, totalHt.add(tva), "ESTIMATION_LOCALE", "provisoire");
    }

    private static BigDecimal money(double v) {
        return BigDecimal.valueOf(v).setScale(2, RoundingMode.HALF_UP);
    }
}
