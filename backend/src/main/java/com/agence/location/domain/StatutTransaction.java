package com.agence.location.domain;

public enum StatutTransaction {
    /** Lien de paiement créé, le client n'a pas encore validé. */
    EN_ATTENTE("En attente"),
    /** Paiement débité. */
    PAYEE("Payée"),
    /** Caution : montant bloqué sur la carte, rien n'est encore débité. */
    AUTORISEE("Autorisée"),
    /** Caution : tout ou partie du montant bloqué a été débité, le reste est libéré. */
    CAPTUREE("Retenue"),
    /** Caution : empreinte annulée par l'agence, aucun débit. */
    LIBEREE("Libérée"),
    /** Caution : l'autorisation a expiré chez la banque avant la régularisation. */
    EXPIREE("Expirée"),
    /** Refus, abandon ou lien expiré. */
    ECHOUEE("Échouée");

    private final String libelle;

    StatutTransaction(String libelle) { this.libelle = libelle; }

    public String getLibelle() { return libelle; }

    public boolean estFinal() {
        return this != EN_ATTENTE && this != AUTORISEE;
    }
}
