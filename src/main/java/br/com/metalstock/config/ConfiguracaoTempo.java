package br.com.metalstock.config;

import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class ConfiguracaoTempo {

    @Bean
    public Clock relogio() {
        return Clock.systemUTC();
    }
}
