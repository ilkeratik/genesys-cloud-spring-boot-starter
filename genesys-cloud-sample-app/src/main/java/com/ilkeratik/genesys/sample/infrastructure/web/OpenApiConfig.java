package com.ilkeratik.genesys.sample.infrastructure.web;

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
                                DDD / Hexagonal sample REST API consuming the lean genesys-cloud-spring-boot-starter ACL. \
                                Application layer owns domain ports (ExternalCrmPort, InteractionHistoryPort, RoutingDirectoryPort), \
                                multi-TTL Caffeine caching (app.cache.*), External CRM + Genesys externalTag 31-day history \
                                (EU/GDPR zero-PII-in-Genesys), and inbound web adapters. \
                                Companion UI: https://github.com/ilkeratik/genesys-contact-history-dashboard""")
                        .license(new License().name("MIT").url("https://opensource.org/licenses/MIT")))
                .servers(List.of(new Server().url("http://localhost:8080").description("Local / WireMock Sandbox")));
    }
}
