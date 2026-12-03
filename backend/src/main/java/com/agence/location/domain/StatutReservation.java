package com.agence.location.domain;

public enum StatutReservation {
    RESERVEE("Réservée"),
    EN_COURS("En cours"),
    TERMINEE("Terminée"),
    ANNULEE("Annulée");

    private final String libelle;

    StatutReservation(String libelle) { this.libelle = libelle; }

    public String getLibelle() { return libelle; }

    /** Une réservation active bloque le véhicule sur sa période. */
    public boolean estActive() {
        return this == RESERVEE || this == EN_COURS;
    }
}
