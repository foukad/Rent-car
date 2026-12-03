package com.agence.location.securite;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * @param jwtSecret         clé HMAC-SHA256 qui signe les jetons (32 caractères minimum)
 * @param dureeJeton        durée de validité d'un jeton
 * @param adminEmail        e-mail du premier gestionnaire créé au démarrage (optionnel)
 * @param adminMotDePasse   mot de passe de ce premier gestionnaire (optionnel)
 */
@ConfigurationProperties(prefix = "location.securite")
public record SecuriteProperties(String jwtSecret, Duration dureeJeton, String adminEmail, String adminMotDePasse) {

    public SecuriteProperties {
        if (jwtSecret == null || jwtSecret.length() < 32) {
            throw new IllegalStateException("location.securite.jwt-secret doit contenir au moins 32 caractères.");
        }
        if (dureeJeton == null) dureeJeton = Duration.ofHours(12);
    }
}
