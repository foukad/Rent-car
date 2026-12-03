package com.agence.location.domain;

public enum Carburant {
    ESSENCE("Essence"),
    DIESEL("Diesel"),
    HYBRIDE("Hybride"),
    ELECTRIQUE("Électrique");

    private final String libelle;

    Carburant(String libelle) { this.libelle = libelle; }

    public String getLibelle() { return libelle; }
}
