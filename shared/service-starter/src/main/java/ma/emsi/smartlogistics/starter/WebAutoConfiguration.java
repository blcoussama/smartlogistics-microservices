package ma.emsi.smartlogistics.starter;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Import;

/** Enregistre le gestionnaire d'erreurs commun dans chaque microservice. */
@AutoConfiguration
@Import(GlobalExceptionHandler.class)
public class WebAutoConfiguration {
}
