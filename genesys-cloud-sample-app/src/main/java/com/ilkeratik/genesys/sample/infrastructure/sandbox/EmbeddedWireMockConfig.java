package com.ilkeratik.genesys.sample.infrastructure.sandbox;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/**
 * Starts an in-process WireMock server when the {@code sandbox} profile is active,
 * allowing the sample API and Genesys Cloud sandbox stubs to run in a single container.
 */
@Configuration
@Profile("sandbox")
public class EmbeddedWireMockConfig {

    private static final Logger log = LoggerFactory.getLogger(EmbeddedWireMockConfig.class);

    @Bean(destroyMethod = "stop")
    public WireMockServer embeddedGenesysWireMock(
            @Value("${app.sandbox.wiremock-port:9090}") int port,
            @Value("${app.sandbox.wiremock-root:/app/wiremock}") String rootDir) {
        WireMockServer server = new WireMockServer(
                WireMockConfiguration.options()
                        .bindAddress("127.0.0.1")
                        .port(port)
                        .usingFilesUnderDirectory(rootDir)
                        .globalTemplating(true)
                        .disableRequestJournal());
        server.start();
        log.info("Started embedded Genesys Cloud WireMock sandbox on 127.0.0.1:{} (root={})", port, rootDir);
        return server;
    }
}
