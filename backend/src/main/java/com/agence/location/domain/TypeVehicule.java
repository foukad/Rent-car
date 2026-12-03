package com.agence.location.domain;

public enum TypeVehicule {
    VOITURE("Voiture"),
    UTILITAIRE("Utilitaire");

    private final String libelle;

    TypeVehicule(String libelle) { this.libelle = libelle; }

    public String getLibelle() { return libelle; }
}
