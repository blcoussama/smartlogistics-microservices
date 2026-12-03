package ma.emsi.smartlogistics.starter;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;

/** Documentation OpenAPI commune : jeton Bearer et serveur = Gateway (les appels du Swagger passent par elle). */
@AutoConfiguration
public class OpenApiAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    OpenAPI smartLogisticsOpenApi(@Value("${spring.application.name:service}") String name,
                                  @Value("${app.openapi.description:Microservice SmartLogistics}") String description) {
        return new OpenAPI()
                .info(new Info().title("SmartLogistics — " + name).version("1.0.0").description(description)
                        .contact(new Contact().name("Oussama BELCADI — EMSI Tanger")))
                .addServersItem(new Server().url("/").description("Via la Gateway (ou en direct)"))
                .components(new Components().addSecuritySchemes("bearer",
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList("bearer"));
    }
}
