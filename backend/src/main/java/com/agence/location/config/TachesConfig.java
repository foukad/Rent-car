package com.agence.location.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Envoi asynchrone des emails et rappels planifiés. */
@Configuration
@EnableAsync
@EnableScheduling
public class TachesConfig {
}
