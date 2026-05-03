package com.kagimbz.loan_service.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Configures the Swagger UI available at:
 * <a href="http://localhost:8083/swagger-ui/index.html">Swagger Link</a>
 *
 * The OpenAPI JSON spec is at:
 * <a href="http://localhost:8083/v3/api-docs">JSON Spec link</a>
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI openAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("KopaFlow - Loan Service API")
                        .description("Manages loan creation, disbursement " +
                                "repayment and the necessary loan state transitions.")
                        .version("1.0.0")
                );
    }
}
