package com.agence.location.service.notification;

/**
 * Canal de diffusion en plus de la notification in-app (enregistrée en base et lue par les applications).
 * Implémentation fournie : email. Un canal push (Firebase Cloud Messaging, APNs) s'ajoute en déclarant
 * un autre bean qui implémente cette interface.
 */
public interface CanalNotification {

    /**
     * @param destinataireEmail adresse du client, ou de l'agence si {@code pourAgence}
     */
    void envoyer(String destinataireEmail, boolean pourAgence, String titre, String message);
}
