package ma.emsi.smartlogistics.starter;

/** Règle métier violée (HTTP 409), par exemple un véhicule déjà en mission. */
public class BusinessRuleException extends RuntimeException {
    public BusinessRuleException(String message) {
        super(message);
    }
}
