package io.github.sametugurlu.einvoice.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI einvoiceOpenApi() {
        return new OpenAPI().info(new Info()
                .title("e-Invoice Validator API")
                .version("0.1.0")
                .description("Validates Turkish e-invoices (simplified UBL-TR XML) against business and tax rules.")
                .license(new License().name("MIT")));
    }
}
