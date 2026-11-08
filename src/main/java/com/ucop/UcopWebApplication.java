package com.ucop;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication(scanBasePackages = "com.ucop")
public class UcopWebApplication {
    public static void main(String[] args) {
        SpringApplication.run(UcopWebApplication.class, args);
    }
}
