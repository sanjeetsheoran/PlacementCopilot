package com.placementcopilot;

import com.placementcopilot.config.AppProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties(AppProperties.class)
public class PlacementCopilotApplication {

    public static void main(String[] args) {
        SpringApplication.run(PlacementCopilotApplication.class, args);
    }
}
