package com.agence.location.service;

import java.math.BigDecimal;

/**
 * Publié par les services à chaque étape d'une réservation ; les notifications (email, in-app)
 * l'écoutent une fois la transaction validée.
 *
 * @param montant montant concerné (paiement, caution) ou {@code null}
 */
public record EvenementReservation(Long reservationId, Type type, BigDecimal montant) {

    public enum Type {
        CREEE, ANNULEE, DEMARREE, CLOTUREE,
        PAIEMENT_RECU, CAUTION_AUTORISEE, CAUTION_LIBEREE, CAUTION_RETENUE, CAUTION_EXPIREE, PAIEMENT_ECHOUE,
        RAPPEL_DEPART
    }

    public EvenementReservation(Long reservationId, Type type) {
        this(reservationId, type, null);
    }
}
