package com.agence.location.domain;

public enum TypePieceJointe {
    PV_PDF("Procès-verbal (PDF)"),
    PHOTO("Photo");

    private final String libelle;

    TypePieceJointe(String libelle) { this.libelle = libelle; }

    public String getLibelle() { return libelle; }
}
