package com.kagimbz.loan_service.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.client.WebClient;

/**
 * Creates named WebClient beans - one for each downstream service.
 */
@Configuration
public class WebClientConfig {

    @Value("${services.product-service.base-url:http://localhost:8081}")
    private String productServiceBaseUrl;

    @Value("${services.customer-service.base-url:http://localhost:8082}")
    private String customerServiceBaseUrl;

    @Bean("productServiceClient")
    public WebClient productServiceClient() {
        return WebClient.builder()
                .baseUrl(productServiceBaseUrl)
                .build();
    }

    @Bean("customerServiceClient")
    public WebClient customerServiceClient() {
        return WebClient.builder()
                .baseUrl(customerServiceBaseUrl)
                .build();
    }
}
