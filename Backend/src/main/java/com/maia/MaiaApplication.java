package com.maia;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class MaiaApplication {

    public static void main(String[] args) {
        SpringApplication.run(MaiaApplication.class, args);
    }
}
