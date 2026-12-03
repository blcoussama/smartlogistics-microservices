package ma.emsi.smartlogistics.starter;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.Optional;

/** Accès à l'utilisateur connecté et à ses attributs métier (claims Keycloak {@code client_id}, {@code driver_id}). */
public final class CurrentUser {

    private CurrentUser() {
    }

    public static Optional<JwtAuthenticationToken> token() {
        Authentication a = SecurityContextHolder.getContext().getAuthentication();
        return a instanceof JwtAuthenticationToken t ? Optional.of(t) : Optional.empty();
    }

    public static String username() {
        return token().map(t -> t.getToken().getClaimAsString("preferred_username")).orElse("system");
    }

    public static boolean hasRole(String role) {
        return token().map(t -> t.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_" + role))).orElse(false);
    }

    /** Identifiant client rattaché au compte (rôle CLIENT), lu dans le claim {@code client_id}. */
    public static Optional<Long> clientId() {
        return longClaim("client_id");
    }

    /** Identifiant chauffeur rattaché au compte (rôle DRIVER), lu dans le claim {@code driver_id}. */
    public static Optional<Long> driverId() {
        return longClaim("driver_id");
    }

    /** Adresse e-mail du compte (claim standard {@code email} du jeton Keycloak). */
    public static Optional<String> email() {
        return token().map(t -> t.getToken().getClaimAsString("email"));
    }

    /** E-mail du compte seulement s'il est vérifié (claim {@code email_verified}) : sert à filtrer des données par adresse. */
    public static Optional<String> verifiedEmail() {
        return token().filter(t -> Boolean.TRUE.equals(t.getToken().getClaimAsBoolean("email_verified")))
                .map(t -> t.getToken().getClaimAsString("email"));
    }

    public static Optional<String> bearer() {
        return token().map(t -> "Bearer " + t.getToken().getTokenValue());
    }

    private static Optional<Long> longClaim(String name) {
        return token().map(t -> t.getToken().getClaims().get(name)).map(String::valueOf).flatMap(v -> {
            try {
                return Optional.of(Long.parseLong(v));
            } catch (NumberFormatException e) {
                return Optional.empty();
            }
        });
    }
}
