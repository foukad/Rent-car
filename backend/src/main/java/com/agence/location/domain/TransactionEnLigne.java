package com.agence.location.domain;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Opération passée chez le prestataire de paiement (Stripe…) pour une réservation. */
@Entity
@Table(name = "transaction_en_ligne", indexes = {
        @Index(name = "idx_transaction_reference_externe", columnList = "referenceExterne", unique = true),
        @Index(name = "idx_transaction_intention", columnList = "intentionId")
})
public class TransactionEnLigne {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    private Reservation reservation;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private NatureTransaction nature;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatutTransaction statut = StatutTransaction.EN_ATTENTE;

    /** Code du prestataire (« stripe », « simulation »). */
    @Column(nullable = false, length = 20)
    private String prestataire;

    /** Identifiant de la session de paiement chez le prestataire (Stripe : cs_…). */
    @Column(length = 120)
    private String referenceExterne;

    /** Identifiant de l'intention de paiement (Stripe : pi_…), connu une fois la carte saisie. */
    @Column(length = 120)
    private String intentionId;

    /** Page de paiement hébergée par le prestataire (vide quand le paiement est immédiat). */
    @Column(length = 1000)
    private String urlPaiement;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal montant;

    /** Caution : montant finalement débité au retour. */
    @Column(precision = 10, scale = 2)
    private BigDecimal montantCapture;

    @Column(length = 255)
    private String message;

    @Column(nullable = false)
    private LocalDateTime creeLe;

    @Column(nullable = false)
    private LocalDateTime majLe;

    @Version
    private Long version;

    public Long getId() { return id; }
    public Reservation getReservation() { return reservation; }
    public void setReservation(Reservation reservation) { this.reservation = reservation; }
    public NatureTransaction getNature() { return nature; }
    public void setNature(NatureTransaction nature) { this.nature = nature; }
    public StatutTransaction getStatut() { return statut; }
    public void setStatut(StatutTransaction statut) { this.statut = statut; }
    public String getPrestataire() { return prestataire; }
    public void setPrestataire(String prestataire) { this.prestataire = prestataire; }
    public String getReferenceExterne() { return referenceExterne; }
    public void setReferenceExterne(String referenceExterne) { this.referenceExterne = referenceExterne; }
    public String getIntentionId() { return intentionId; }
    public void setIntentionId(String intentionId) { this.intentionId = intentionId; }
    public String getUrlPaiement() { return urlPaiement; }
    public void setUrlPaiement(String urlPaiement) { this.urlPaiement = urlPaiement; }
    public BigDecimal getMontant() { return montant; }
    public void setMontant(BigDecimal montant) { this.montant = montant; }
    public BigDecimal getMontantCapture() { return montantCapture; }
    public void setMontantCapture(BigDecimal montantCapture) { this.montantCapture = montantCapture; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    public LocalDateTime getCreeLe() { return creeLe; }
    public void setCreeLe(LocalDateTime creeLe) { this.creeLe = creeLe; }
    public LocalDateTime getMajLe() { return majLe; }
    public void setMajLe(LocalDateTime majLe) { this.majLe = majLe; }
}
