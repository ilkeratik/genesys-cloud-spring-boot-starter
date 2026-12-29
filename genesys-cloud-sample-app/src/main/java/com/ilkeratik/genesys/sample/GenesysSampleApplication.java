package com.ilkeratik.genesys.sample;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Notice there is NO {@code @EnableFeignClients}, NO {@code @EnableCaching}, and
 * NO {@code @ConfigurationPropertiesScan} — everything is auto-configured by
 * {@code genesys-cloud-spring-boot-starter}.
 */
@SpringBootApplication
public class GenesysSampleApplication {

    public static void main(String[] args) {
        SpringApplication.run(GenesysSampleApplication.class, args);
    }
}
