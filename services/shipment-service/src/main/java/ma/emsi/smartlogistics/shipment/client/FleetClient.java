package ma.emsi.smartlogistics.shipment.client;

import ma.emsi.smartlogistics.shipment.client.RemoteDtos.DriverInfo;
import ma.emsi.smartlogistics.shipment.client.RemoteDtos.VehicleInfo;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/** Appel synchrone (OpenFeign) vers fleet-service. */
@FeignClient(name = "fleet-service", path = "/api/fleet")
public interface FleetClient {

    @GetMapping("/vehicles/{id}")
    VehicleInfo vehicle(@PathVariable("id") Long id);

    @GetMapping("/drivers/{id}")
    DriverInfo driver(@PathVariable("id") Long id);
}
