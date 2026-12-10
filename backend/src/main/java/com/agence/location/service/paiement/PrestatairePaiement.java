package com.agence.location.service.paiement;

import java.math.BigDecimal;
import java.util.Optional;

/**
 * Prestataire de paiement en ligne. L'application ne dépend que de cette interface :
 * changer de prestataire (Stripe, Adyen, PayPlug, Lyra…) revient à fournir une autre implémentation
 * et à la sélectionner avec {@code location.paiement.prestataire}.
 */
public interface PrestatairePaiement {

    /** Code enregistré sur chaque transaction (« stripe », « simulation »…). */
    String code();

    /**
     * Ouvre une session de paiement hébergée par le prestataire.
     *
     * @param demande montant, libellé, et {@code captureDifferee = true} pour une empreinte de caution
     */
    SessionPaiement creerSession(DemandePaiement demande);

    /** Relit l'état d'une session chez le prestataire (après un webhook ou à la demande de l'application). */
    EtatPaiement consulter(String referenceExterne);

    /** Débite tout ou partie d'une empreinte ; le reste est libéré automatiquement. */
    void capturer(String intentionId, BigDecimal montant);

    /** Annule une empreinte sans rien débiter. */
    void liberer(String intentionId);

    /**
     * Vérifie la signature d'une notification serveur à serveur et en extrait la référence concernée.
     * Vide si l'événement n'intéresse pas l'application.
     *
     * @throws SecurityException si la signature est invalide
     */
    Optional<NotificationPrestataire> lireNotification(String corps, String signature);

    record DemandePaiement(long transactionId, String referenceReservation, String libelle, BigDecimal montant,
                           String devise, boolean captureDifferee, String emailClient, String urlRetour) {
    }

    /**
     * @param url  page de paiement à ouvrir ; {@code null} si le paiement est déjà confirmé (simulation)
     */
    record SessionPaiement(String referenceExterne, String url, EtatPaiement etatImmediat) {
    }

    enum Statut { EN_ATTENTE, PAYE, AUTORISE, ANNULE, ECHOUE }

    record EtatPaiement(Statut statut, String intentionId, String message) {
    }

    /** Une seule des deux références est renseignée selon le type d'événement. */
    record NotificationPrestataire(String referenceExterne, String intentionId) {
    }
}
