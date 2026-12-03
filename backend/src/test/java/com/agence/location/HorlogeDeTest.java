package com.agence.location;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

/** Fige « aujourd'hui » au lundi 4 janvier 2027 pour des tests reproductibles. */
@TestConfiguration
public class HorlogeDeTest {

    public static final LocalDate AUJOURDHUI = LocalDate.of(2027, 1, 4);

    @Bean
    @Primary
    Clock horlogeFixe() {
        ZoneId zone = ZoneId.systemDefault();
        return Clock.fixed(AUJOURDHUI.atTime(10, 0).atZone(zone).toInstant(), zone);
    }
}
