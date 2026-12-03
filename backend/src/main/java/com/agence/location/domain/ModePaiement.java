package com.agence.location.domain;

public enum ModePaiement {
    CARTE("Carte bancaire"),
    ESPECES("Espèces"),
    VIREMENT("Virement"),
    CHEQUE("Chèque");

    private final String libelle;

    ModePaiement(String libelle) { this.libelle = libelle; }

    public String getLibelle() { return libelle; }
}
