package com.yx.paicli.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AppConfig {

    @Bean
    public PaiCliConfig paiCliConfig() {
        return PaiCliConfig.load();
    }
}
