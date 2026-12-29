package com.ilkeratik.genesys.sample.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.servers.Server;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI genesysSampleOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Genesys Cloud Spring Boot Sample API")
                        .version("1.0.0")
                        .description("""
                                Sample REST API powered by genesys-cloud-spring-boot-starter. \
                                Exposes cached routing/user lookups, External Contacts 360° profiles, \
                                enriched 31-day contact history, recordings metadata, and Caffeine cache telemetry. \
                                Companion UI: https://github.com/ilkeratik/genesys-contact-history-dashboard""")
                        .license(new License().name("MIT").url("https://opensource.org/licenses/MIT")))
                .servers(List.of(new Server().url("http://localhost:8080").description("Local / WireMock Sandbox")));
    }
}
