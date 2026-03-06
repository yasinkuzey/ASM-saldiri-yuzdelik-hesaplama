package com.asm;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@EnableAsync
public class AsmApplication {
    public static void main(String[] args) {
        SpringApplication.run(AsmApplication.class, args);
    }
}
