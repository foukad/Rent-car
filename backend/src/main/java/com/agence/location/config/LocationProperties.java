package com.agence.location.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;

/**
 * Règles tarifaires de l'agence, modifiables dans application.yml (préfixe "location").
 *
 * @param kmInclusParJour       kilomètres inclus par jour de location
 * @param prixKmSupplementaire  prix de chaque kilomètre au-delà du forfait
 * @param majorationRetard      coefficient appliqué au tarif journalier par jour de retard (ex. 1.5)
 * @param anneesPermisVoiture   ancienneté de permis minimale pour une voiture
 * @param anneesPermisUtilitaire ancienneté de permis minimale pour un utilitaire
 */
@ConfigurationProperties(prefix = "location")
public record LocationProperties(
        int kmInclusParJour,
        BigDecimal prixKmSupplementaire,
        BigDecimal majorationRetard,
        int anneesPermisVoiture,
        int anneesPermisUtilitaire) {
}
