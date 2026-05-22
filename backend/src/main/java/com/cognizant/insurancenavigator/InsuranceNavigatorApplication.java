package com.cognizant.insurancenavigator;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class InsuranceNavigatorApplication {

    public static void main(String[] args) {
        SpringApplication.run(InsuranceNavigatorApplication.class, args);
    }
}
