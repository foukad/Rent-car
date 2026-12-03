package com.agence.location.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration
public class HorlogeConfig {

    /** Horloge injectable : les tests peuvent la remplacer pour figer « aujourd'hui ». */
    @Bean
    public Clock clock() {
        return Clock.systemDefaultZone();
    }
}
