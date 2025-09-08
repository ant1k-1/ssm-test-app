package com.example.ssmtestapp.fw.spring;

import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.transaction.annotation.EnableTransactionManagement;

@EnableTransactionManagement(order = 0)
@EnableJpaRepositories("com.example.ssmtestapp.adapter.persistence")
@EntityScan({"com.example.ssmtestapp.adapter.persistence", "com.example.ssmtestapp.domain"})
@Configuration
public class PersistenceConfig {
}
