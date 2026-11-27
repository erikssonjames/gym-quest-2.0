package com.gymquest;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class GymQuestApplication {

    public static void main(String[] args) {
        SpringApplication.run(GymQuestApplication.class, args);
    }
}
