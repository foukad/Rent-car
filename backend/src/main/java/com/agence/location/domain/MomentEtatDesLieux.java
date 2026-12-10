package com.agence.location.domain;

public enum MomentEtatDesLieux {
    DEPART("Départ"),
    RETOUR("Retour");

    private final String libelle;

    MomentEtatDesLieux(String libelle) { this.libelle = libelle; }

    public String getLibelle() { return libelle; }
}
