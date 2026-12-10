package com.agence.location.domain;

public enum GraviteDommage {
    LEGER("Léger"),
    MOYEN("Moyen"),
    IMPORTANT("Important");

    private final String libelle;

    GraviteDommage(String libelle) { this.libelle = libelle; }

    public String getLibelle() { return libelle; }
}
