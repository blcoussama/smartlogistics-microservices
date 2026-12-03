package ma.emsi.smartlogistics.starter;

import feign.RequestInterceptor;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.context.annotation.Bean;

/** Relais du jeton : un appel Feign inter-services transporte le jeton de l'utilisateur à l'origine de la requête. */
@AutoConfiguration
@ConditionalOnClass(RequestInterceptor.class)
public class FeignAuthRelayAutoConfiguration {

    @Bean
    RequestInterceptor bearerRelayInterceptor() {
        return template -> CurrentUser.bearer().ifPresent(b -> template.header("Authorization", b));
    }
}
