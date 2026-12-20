package com.clearplay;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class ClearPlayApplication {

    public static void main(String[] args) {
        SpringApplication.run(ClearPlayApplication.class, args);
    }
}
