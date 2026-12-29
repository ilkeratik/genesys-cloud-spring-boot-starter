package com.ilkeratik.genesys;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cloud.openfeign.EnableFeignClients;

@SpringBootApplication
@EnableFeignClients(basePackages = {"com.ilkeratik.genesys.auth", "com.ilkeratik.genesys.client"})
@EnableCaching
@ConfigurationPropertiesScan
public class GenesysStarterApplication {

    public static void main(String[] args) {
        SpringApplication.run(GenesysStarterApplication.class, args);
    }
}
