package com.ats;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Core recruitment service: a DDD modular monolith holding the job, candidate, interview and reporting modules.
 * Each module keeps its own {@code api -> application -> domain <- infrastructure} layers under
 * {@code com.ats.<module>} and talks to the others only through the interfaces in {@code ats-contracts}
 * (in-process here), so a module can later be split into its own service by swapping those beans for HTTP clients.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class CoreServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(CoreServiceApplication.class, args);
    }
}
