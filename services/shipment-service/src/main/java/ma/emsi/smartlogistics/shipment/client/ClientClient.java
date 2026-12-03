package ma.emsi.smartlogistics.shipment.client;

import ma.emsi.smartlogistics.shipment.client.RemoteDtos.ClientInfo;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/** Appel synchrone (OpenFeign) vers client-service, résolu par Eureka (« client-service ») et équilibré (LoadBalancer). */
@FeignClient(name = "client-service", path = "/api/clients")
public interface ClientClient {

    @GetMapping("/{id}")
    ClientInfo get(@PathVariable("id") Long id);
}
