package com.agence.location.service.notification;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param emailActif   envoie réellement les emails (sinon ils sont seulement journalisés) ; nécessite spring.mail.host
 * @param expediteur   adresse « From » des emails
 * @param emailAgence  adresse de l'agence qui reçoit les alertes (nouvelle réservation, caution expirée…)
 */
@ConfigurationProperties(prefix = "location.notifications")
public record NotificationProperties(boolean emailActif, String expediteur, String emailAgence) {

    public NotificationProperties {
        if (expediteur == null || expediteur.isBlank()) expediteur = "Location Véhicules <no-reply@agence.fr>";
    }
}
