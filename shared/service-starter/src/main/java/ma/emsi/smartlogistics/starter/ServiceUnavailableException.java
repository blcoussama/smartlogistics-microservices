package ma.emsi.smartlogistics.starter;

/** Dépendance momentanément indisponible (HTTP 503) : réponse de repli d'un circuit breaker. */
public class ServiceUnavailableException extends RuntimeException {
    public ServiceUnavailableException(String message) {
        super(message);
    }
}
