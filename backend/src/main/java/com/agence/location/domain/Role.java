package com.agence.location.domain;

public enum Role {
    CLIENT("Client"),
    GESTIONNAIRE("Gestionnaire");

    private final String libelle;

    Role(String libelle) { this.libelle = libelle; }

    public String getLibelle() { return libelle; }
}
