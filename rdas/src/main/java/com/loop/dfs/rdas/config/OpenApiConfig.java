package com.loop.dfs.rdas.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** OpenAPI / Swagger UI metadata. UI is served at {@code /swagger-ui.html}, spec at {@code /v3/api-docs}. */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI rdasOpenApi() {
        return new OpenAPI().info(new Info()
                .title("Reference Data Aggregation Service (RDAS) API")
                .version("v1")
                .description("Single source of truth for country, currency, language and geographical "
                        + "reference data. Aggregates an upstream CountryInfo SOAP service and exposes "
                        + "fast, filterable, paginated REST/JSON endpoints.")
                .contact(new Contact().name("LOOP DFS - Digital Business"))
                .license(new License().name("Proprietary")));
    }
}
