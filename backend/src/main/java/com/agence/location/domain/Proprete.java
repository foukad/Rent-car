package com.agence.location.domain;

public enum Proprete {
    PROPRE("Propre"),
    CORRECT("Correct"),
    SALE("À nettoyer");

    private final String libelle;

    Proprete(String libelle) { this.libelle = libelle; }

    public String getLibelle() { return libelle; }
}
