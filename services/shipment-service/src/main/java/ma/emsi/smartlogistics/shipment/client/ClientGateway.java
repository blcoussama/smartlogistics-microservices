package ma.emsi.smartlogistics.shipment.client;

import feign.FeignException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import ma.emsi.smartlogistics.shipment.client.RemoteDtos.ClientInfo;
import ma.emsi.smartlogistics.starter.ResourceNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Accès résilient à client-service : jusqu'à 3 essais (Retry, à l'extérieur) d'un appel protégé par un circuit breaker. Si le service est en panne, la
 * méthode de repli renvoie un client « non vérifié » : l'expédition est quand même enregistrée (mode dégradé).
 */
@Component
public class ClientGateway {

    private static final Logger log = LoggerFactory.getLogger(ClientGateway.class);

    private final ClientClient client;

    public ClientGateway(ClientClient client) {
        this.client = client;
    }

    @Retry(name = "clientService", fallbackMethod = "fallback")
    @CircuitBreaker(name = "clientService")
    public ClientInfo find(Long id) {
        ClientInfo c = client.get(id);
        return new ClientInfo(c.id(), c.code(), c.companyName(), c.email(), c.active(), true);
    }

    ClientInfo fallback(Long id, Throwable t) {
        if (t instanceof FeignException.NotFound) {
            throw new ResourceNotFoundException("Client", id);
        }
        log.warn("client-service indisponible ({}), client {} accepté en mode dégradé", t.toString(), id);
        return ClientInfo.unverified(id);
    }
}
