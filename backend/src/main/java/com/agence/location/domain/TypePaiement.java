package com.agence.location.domain;

public enum TypePaiement {
    ACOMPTE("Acompte"),
    SOLDE("Solde"),
    CAUTION("Dépôt de caution"),
    RESTITUTION_CAUTION("Restitution de caution");

    private final String libelle;

    TypePaiement(String libelle) { this.libelle = libelle; }

    public String getLibelle() { return libelle; }

    /** Compte dans le règlement de la location (hors caution). */
    public boolean regleLaLocation() {
        return this == ACOMPTE || this == SOLDE;
    }
}
