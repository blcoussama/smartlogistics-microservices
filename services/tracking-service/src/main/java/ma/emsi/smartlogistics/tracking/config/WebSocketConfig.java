package ma.emsi.smartlogistics.tracking.config;

import ma.emsi.smartlogistics.starter.KeycloakRoleConverter;
import ma.emsi.smartlogistics.tracking.live.TrackingQueryService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessageDeliveryException;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

/**
 * STOMP sur WebSocket ({@code /ws}). Le navigateur ne peut pas envoyer d'en-tête HTTP à l'ouverture d'un WebSocket :
 * le jeton est donc passé dans la trame STOMP CONNECT et vérifié ici ; chaque abonnement est ensuite autorisé
 * (/topic/live : répartiteurs ; /topic/shipments/{id} : ayants droit de l'expédition).
 */
@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private final JwtDecoder jwtDecoder;
    private final TrackingQueryService tracking;
    private final String[] allowedOrigins;

    public WebSocketConfig(JwtDecoder jwtDecoder, TrackingQueryService tracking,
                           @Value("${app.cors.allowed-origins:http://localhost:4200}") String[] allowedOrigins) {
        this.jwtDecoder = jwtDecoder;
        this.tracking = tracking;
        this.allowedOrigins = allowedOrigins;
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws").setAllowedOriginPatterns(allowedOrigins);
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        registry.enableSimpleBroker("/topic");
        registry.setApplicationDestinationPrefixes("/app");
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(new ChannelInterceptor() {
            @Override
            public Message<?> preSend(Message<?> message, MessageChannel channel) {
                StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
                if (accessor == null || accessor.getCommand() == null) {
                    return message;
                }
                if (accessor.getCommand() == StompCommand.CONNECT) {
                    String header = accessor.getFirstNativeHeader("Authorization");
                    if (header == null || !header.startsWith("Bearer ")) {
                        throw new MessageDeliveryException("Jeton manquant dans la trame CONNECT");
                    }
                    try {
                        accessor.setUser(new KeycloakRoleConverter().convert(jwtDecoder.decode(header.substring(7))));
                    } catch (JwtException e) {
                        throw new MessageDeliveryException("Jeton invalide : " + e.getMessage());
                    }
                } else if (accessor.getCommand() == StompCommand.SUBSCRIBE) {
                    authorizeSubscription((Authentication) accessor.getUser(), accessor.getDestination());
                }
                return message;
            }
        });
    }

    private void authorizeSubscription(Authentication user, String destination) {
        if (user == null || destination == null) {
            throw new MessageDeliveryException("Abonnement refusé : non authentifié");
        }
        boolean manager = user.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN") || a.getAuthority().equals("ROLE_DISPATCHER"));
        if (destination.equals("/topic/live") && manager) {
            return;
        }
        if (destination.startsWith("/topic/shipments/")) {
            Long id = Long.valueOf(destination.substring("/topic/shipments/".length()));
            if (tracking.canSee(user, id)) {
                return;
            }
        }
        throw new MessageDeliveryException("Abonnement refusé à " + destination);
    }
}
