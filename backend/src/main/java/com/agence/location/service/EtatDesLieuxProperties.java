package com.agence.location.service;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;

/**
 * @param prixHuitiemeCarburant  facturé par huitième de réservoir (ou de batterie) manquant au retour
 */
@ConfigurationProperties(prefix = "location.etat-des-lieux")
public record EtatDesLieuxProperties(BigDecimal prixHuitiemeCarburant) {

    public EtatDesLieuxProperties {
        if (prixHuitiemeCarburant == null) prixHuitiemeCarburant = new BigDecimal("15.00");
    }
}
