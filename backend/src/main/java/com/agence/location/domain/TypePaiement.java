package com.agence.location.domain;

public enum TypePaiement {
    ACOMPTE("Acompte"),
    SOLDE("Solde"),
    CAUTION("Dépôt de caution"),
    RESTITUTION_CAUTION("Restitution de caution"),
    /** Partie de l'empreinte bancaire débitée au retour pour couvrir les frais (dommages, carburant…). */
    RETENUE_CAUTION("Retenue sur caution");

    private final String libelle;

    TypePaiement(String libelle) { this.libelle = libelle; }

    public String getLibelle() { return libelle; }

    /** Types qu'on peut enregistrer à la main (la retenue sur caution passe par la régularisation de l'empreinte). */
    public static java.util.List<TypePaiement> saisissables() {
        return java.util.List.of(ACOMPTE, SOLDE, CAUTION, RESTITUTION_CAUTION);
    }

    /** Compte dans le règlement de la location (hors caution). */
    public boolean regleLaLocation() {
        return this == ACOMPTE || this == SOLDE || this == RETENUE_CAUTION;
    }
}
