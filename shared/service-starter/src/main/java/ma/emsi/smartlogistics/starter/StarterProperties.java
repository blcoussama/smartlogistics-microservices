package ma.emsi.smartlogistics.starter;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Réglages communs de sécurité.
 *
 * @param issuer       émetteur attendu dans les jetons (URL publique du realm Keycloak, ex. http://localhost:8180/realms/smartlogistics)
 * @param jwkSetUri    URL interne des clés publiques du realm (ex. http://keycloak:8080/realms/smartlogistics/protocol/openid-connect/certs)
 * @param publicPaths  chemins accessibles sans jeton, en plus des chemins techniques (actuator, Swagger)
 */
@ConfigurationProperties(prefix = "app.security")
public record StarterProperties(String issuer, String jwkSetUri, String[] publicPaths) {
}
