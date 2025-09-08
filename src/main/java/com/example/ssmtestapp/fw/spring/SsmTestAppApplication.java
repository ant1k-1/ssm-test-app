package com.example.ssmtestapp.fw.spring;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.ComponentScan;

@ComponentScan(basePackages = {"com.example.ssmtestapp"})
@SpringBootApplication
public class SsmTestAppApplication {

    public static void main(String[] args) {
        SpringApplication.run(SsmTestAppApplication.class, args);
    }
}
