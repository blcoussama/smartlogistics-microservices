package ma.emsi.smartlogistics.shipment.client;

import feign.FeignException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import ma.emsi.smartlogistics.shipment.client.RemoteDtos.DriverInfo;
import ma.emsi.smartlogistics.shipment.client.RemoteDtos.VehicleInfo;
import ma.emsi.smartlogistics.starter.ResourceNotFoundException;
import ma.emsi.smartlogistics.starter.ServiceUnavailableException;
import org.springframework.stereotype.Component;

/**
 * Accès résilient à fleet-service. Une affectation ne peut pas se faire sans vérifier la disponibilité : la méthode
 * de repli répond donc par une erreur 503 claire, au lieu d'un délai d'attente ou d'une erreur 500.
 */
@Component
public class FleetGateway {

    private final FleetClient fleet;

    public FleetGateway(FleetClient fleet) {
        this.fleet = fleet;
    }

    @Retry(name = "fleetService", fallbackMethod = "vehicleFallback")
    @CircuitBreaker(name = "fleetService")
    public VehicleInfo vehicle(Long id) {
        return fleet.vehicle(id);
    }

    @Retry(name = "fleetService", fallbackMethod = "driverFallback")
    @CircuitBreaker(name = "fleetService")
    public DriverInfo driver(Long id) {
        return fleet.driver(id);
    }

    VehicleInfo vehicleFallback(Long id, Throwable t) {
        if (t instanceof FeignException.NotFound) {
            throw new ResourceNotFoundException("Véhicule", id);
        }
        throw new ServiceUnavailableException("Le service flotte ne répond pas : affectation impossible pour le moment, réessayez");
    }

    DriverInfo driverFallback(Long id, Throwable t) {
        if (t instanceof FeignException.NotFound) {
            throw new ResourceNotFoundException("Chauffeur", id);
        }
        throw new ServiceUnavailableException("Le service flotte ne répond pas : affectation impossible pour le moment, réessayez");
    }
}
