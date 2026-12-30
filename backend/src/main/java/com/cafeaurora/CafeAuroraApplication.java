package com.cafeaurora;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class CafeAuroraApplication {

    public static void main(String[] args) {
        SpringApplication.run(CafeAuroraApplication.class, args);
    }
}
