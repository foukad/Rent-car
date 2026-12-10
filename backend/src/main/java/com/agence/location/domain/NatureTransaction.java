package com.agence.location.domain;

public enum NatureTransaction {
    /** Règlement de la location (acompte ou solde) débité immédiatement. */
    PAIEMENT("Paiement en ligne"),
    /** Empreinte bancaire : montant bloqué sur la carte, capturé (tout ou partie) ou libéré au retour. */
    CAUTION("Pré-autorisation de caution");

    private final String libelle;

    NatureTransaction(String libelle) { this.libelle = libelle; }

    public String getLibelle() { return libelle; }
}
