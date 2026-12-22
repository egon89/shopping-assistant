package dev.study.shopping;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Every package directly below this one is a Spring Modulith application module (a bounded context):
 * {@code catalog}, {@code payments}, {@code orders}, {@code notifications} and the {@code shared} kernel.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class ShoppingAssistantApplication {

    public static void main(String[] args) {
        SpringApplication.run(ShoppingAssistantApplication.class, args);
    }
}
