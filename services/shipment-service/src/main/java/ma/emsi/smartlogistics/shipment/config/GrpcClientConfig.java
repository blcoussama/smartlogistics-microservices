package ma.emsi.smartlogistics.shipment.config;

import io.grpc.CallOptions;
import io.grpc.Channel;
import io.grpc.ClientCall;
import io.grpc.ClientInterceptor;
import io.grpc.ForwardingClientCall;
import io.grpc.Metadata;
import io.grpc.MethodDescriptor;
import ma.emsi.smartlogistics.pricing.grpc.PricingServiceGrpc;
import ma.emsi.smartlogistics.starter.CurrentUser;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.grpc.client.ChannelBuilderOptions;
import org.springframework.grpc.client.GrpcChannelFactory;

import java.util.List;

/**
 * Canal gRPC « billing » (adresse : spring.grpc.client.channels.billing.address). Le serveur gRPC de billing-service
 * exige un JWT : l'intercepteur recopie le jeton de l'utilisateur de la requête HTTP en cours dans les métadonnées
 * {@code authorization} de l'appel (même principe que la propagation du jeton dans les appels Feign).
 */
@Configuration
public class GrpcClientConfig {

    static final Metadata.Key<String> AUTHORIZATION = Metadata.Key.of("authorization", Metadata.ASCII_STRING_MARSHALLER);

    @Bean
    PricingServiceGrpc.PricingServiceBlockingStub pricingStub(GrpcChannelFactory channels) {
        return PricingServiceGrpc.newBlockingStub(channels.createChannel("billing",
                ChannelBuilderOptions.defaults().withInterceptors(List.of(new JwtRelayInterceptor()))));
    }

    static final class JwtRelayInterceptor implements ClientInterceptor {
        @Override
        public <ReqT, RespT> ClientCall<ReqT, RespT> interceptCall(MethodDescriptor<ReqT, RespT> method, CallOptions options,
                                                                   Channel next) {
            return new ForwardingClientCall.SimpleForwardingClientCall<>(next.newCall(method, options)) {
                @Override
                public void start(Listener<RespT> listener, Metadata headers) {
                    CurrentUser.bearer().ifPresent(b -> headers.put(AUTHORIZATION, b));
                    super.start(listener, headers);
                }
            };
        }
    }
}
