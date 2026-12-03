package com.agence.location.domain;

public enum StatutVehicule {
    DISPONIBLE("Disponible"),
    LOUE("Loué"),
    MAINTENANCE("En maintenance"),
    HORS_SERVICE("Hors service");

    private final String libelle;

    StatutVehicule(String libelle) { this.libelle = libelle; }

    public String getLibelle() { return libelle; }
}
