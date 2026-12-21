package com.venus.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class VenusGatewayApplication {
    static void main(String[] args) {
        SpringApplication.run(VenusGatewayApplication.class, args);
    }
}
