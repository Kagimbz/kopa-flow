package com.kagimbz.customer_service.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Configures the Swagger UI available at:
 * <a href="http://localhost:8082/swagger-ui/index.html">Swagger Link</a>
 *
 * The OpenAPI JSON spec is at:
 * <a href="http://localhost:8082/v3/api-docs">JSON Spec link</a>
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI openAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("KopaFlow - Customer Service API")
                        .description("Manages customer profiles, loan limits " +
                                "tracks outstanding balance.")
                        .version("1.0.0")
                );
    }
}
