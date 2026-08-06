package com.yx.paicli.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

// 找个第三方来加载PaiCLiConfig,因为PaiCLiConfig没办法自己加载自己
@Configuration
public class AppConfig {

    @Bean
    public PaiCliConfig paiCliConfig() {
        return PaiCliConfig.load();
    }

    @Bean
    public ObjectMapper objectMapper() {
        return new ObjectMapper();
    }
}
