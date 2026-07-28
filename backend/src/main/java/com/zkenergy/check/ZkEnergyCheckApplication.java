package com.zkenergy.check;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class ZkEnergyCheckApplication {
    public static void main(String[] args) {
        SpringApplication.run(ZkEnergyCheckApplication.class, args);
    }
}
