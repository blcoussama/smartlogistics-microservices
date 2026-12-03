package ma.emsi.smartlogistics.shipment.config;

import ma.emsi.smartlogistics.pricing.grpc.PricingServiceGrpc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.grpc.client.GrpcChannelFactory;

/** Canal gRPC « billing » (adresse dans la configuration : spring.grpc.client.channels.billing.address). */
@Configuration
public class GrpcClientConfig {

    @Bean
    PricingServiceGrpc.PricingServiceBlockingStub pricingStub(GrpcChannelFactory channels) {
        return PricingServiceGrpc.newBlockingStub(channels.createChannel("billing"));
    }
}
