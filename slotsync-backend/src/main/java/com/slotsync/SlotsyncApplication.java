package com.slotsync;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class SlotsyncApplication {

    public static void main(String[] args) {
        SpringApplication.run(SlotsyncApplication.class, args);
    }
}
