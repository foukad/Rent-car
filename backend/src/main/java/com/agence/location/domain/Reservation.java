package com.agence.location.domain;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Une réservation devient un contrat de location au départ du véhicule
 * (statut EN_COURS), puis est clôturée au retour (TERMINEE).
 */
@Entity
@Table(name = "reservation", indexes = {
        @Index(name = "idx_reservation_vehicule_dates", columnList = "vehicule_id, dateDebut, dateFin")
})
public class Reservation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 20)
    private String reference;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    private Client client;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    private Vehicule vehicule;

    @Column(nullable = false)
    private LocalDate dateDebut;

    @Column(nullable = false)
    private LocalDate dateFin;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatutReservation statut = StatutReservation.RESERVEE;

    /** Tarif journalier figé à la réservation. */
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal tarifJournalier;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal montantPrevu;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal caution;

    private Integer kmDepart;
    private LocalDateTime dateDepart;

    private Integer kmRetour;
    private LocalDate dateRetourEffective;

    @Column(precision = 10, scale = 2)
    private BigDecimal fraisRetard = BigDecimal.ZERO;

    @Column(precision = 10, scale = 2)
    private BigDecimal fraisKilometrage = BigDecimal.ZERO;

    @Column(precision = 10, scale = 2)
    private BigDecimal fraisDommages = BigDecimal.ZERO;

    /** Carburant (ou charge) manquant au retour par rapport au départ. */
    @Column(precision = 10, scale = 2)
    private BigDecimal fraisCarburant = BigDecimal.ZERO;

    /** Le rappel « départ demain » a déjà été envoyé au client. */
    @Column(nullable = false)
    private boolean rappelEnvoye;

    @Column(length = 1000)
    private String etatRetour;

    @Column(length = 1000)
    private String notes;

    @Column(nullable = false)
    private LocalDateTime creeLe = LocalDateTime.now();

    @OneToMany(mappedBy = "reservation", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("date ASC")
    private List<Paiement> paiements = new ArrayList<>();

    @OneToMany(mappedBy = "reservation", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("moment ASC")
    private List<EtatDesLieux> etatsDesLieux = new ArrayList<>();

    @OneToMany(mappedBy = "reservation")
    @OrderBy("creeLe ASC")
    private List<TransactionEnLigne> transactions = new ArrayList<>();

    @Version
    private Long version;

    public BigDecimal getMontantTotal() {
        return montantPrevu
                .add(nz(fraisRetard))
                .add(nz(fraisKilometrage))
                .add(nz(fraisDommages))
                .add(nz(fraisCarburant));
    }

    public BigDecimal getMontantRegle() {
        return paiements.stream()
                .filter(p -> p.getType().regleLaLocation())
                .map(Paiement::getMontant)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public BigDecimal getResteAPayer() {
        return getMontantTotal().subtract(getMontantRegle()).max(BigDecimal.ZERO);
    }

    /** Caution encaissée moins caution restituée. */
    public BigDecimal getCautionDetenue() {
        BigDecimal solde = BigDecimal.ZERO;
        for (Paiement p : paiements) {
            if (p.getType() == TypePaiement.CAUTION) solde = solde.add(p.getMontant());
            if (p.getType() == TypePaiement.RESTITUTION_CAUTION) solde = solde.subtract(p.getMontant());
        }
        return solde;
    }

    public Integer getKmParcourus() {
        return (kmDepart != null && kmRetour != null) ? kmRetour - kmDepart : null;
    }

    public boolean isEnRetard() {
        return statut == StatutReservation.EN_COURS && LocalDate.now().isAfter(dateFin);
    }

    public Optional<EtatDesLieux> etatDesLieux(MomentEtatDesLieux moment) {
        return etatsDesLieux.stream().filter(e -> e.getMoment() == moment).findFirst();
    }

    public void ajouterEtatDesLieux(EtatDesLieux edl) {
        edl.setReservation(this);
        etatsDesLieux.add(edl);
    }

    /** Pré-autorisation de caution en cours de validité ou la plus récente. */
    public Optional<TransactionEnLigne> getCautionEnLigne() {
        return transactions.stream()
                .filter(t -> t.getNature() == NatureTransaction.CAUTION && t.getStatut() != StatutTransaction.ECHOUEE)
                .reduce((a, b) -> b);
    }

    /** Montant actuellement bloqué sur la carte du client (0 si aucune empreinte active). */
    public BigDecimal getCautionPreautorisee() {
        return getCautionEnLigne()
                .filter(t -> t.getStatut() == StatutTransaction.AUTORISEE)
                .map(TransactionEnLigne::getMontant)
                .orElse(BigDecimal.ZERO);
    }

    /** Retenue suggérée sur l'empreinte au retour : le reste à payer, dans la limite du montant bloqué. */
    public BigDecimal getRetenueCautionProposee() {
        if (statut != StatutReservation.TERMINEE) return BigDecimal.ZERO;
        return getResteAPayer().min(getCautionPreautorisee());
    }

    public void ajouterPaiement(Paiement paiement) {
        paiement.setReservation(this);
        paiements.add(paiement);
    }

    private static BigDecimal nz(BigDecimal v) { return v == null ? BigDecimal.ZERO : v; }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getReference() { return reference; }
    public void setReference(String reference) { this.reference = reference; }
    public Client getClient() { return client; }
    public void setClient(Client client) { this.client = client; }
    public Vehicule getVehicule() { return vehicule; }
    public void setVehicule(Vehicule vehicule) { this.vehicule = vehicule; }
    public LocalDate getDateDebut() { return dateDebut; }
    public void setDateDebut(LocalDate dateDebut) { this.dateDebut = dateDebut; }
    public LocalDate getDateFin() { return dateFin; }
    public void setDateFin(LocalDate dateFin) { this.dateFin = dateFin; }
    public StatutReservation getStatut() { return statut; }
    public void setStatut(StatutReservation statut) { this.statut = statut; }
    public BigDecimal getTarifJournalier() { return tarifJournalier; }
    public void setTarifJournalier(BigDecimal tarifJournalier) { this.tarifJournalier = tarifJournalier; }
    public BigDecimal getMontantPrevu() { return montantPrevu; }
    public void setMontantPrevu(BigDecimal montantPrevu) { this.montantPrevu = montantPrevu; }
    public BigDecimal getCaution() { return caution; }
    public void setCaution(BigDecimal caution) { this.caution = caution; }
    public Integer getKmDepart() { return kmDepart; }
    public void setKmDepart(Integer kmDepart) { this.kmDepart = kmDepart; }
    public LocalDateTime getDateDepart() { return dateDepart; }
    public void setDateDepart(LocalDateTime dateDepart) { this.dateDepart = dateDepart; }
    public Integer getKmRetour() { return kmRetour; }
    public void setKmRetour(Integer kmRetour) { this.kmRetour = kmRetour; }
    public LocalDate getDateRetourEffective() { return dateRetourEffective; }
    public void setDateRetourEffective(LocalDate dateRetourEffective) { this.dateRetourEffective = dateRetourEffective; }
    public BigDecimal getFraisRetard() { return fraisRetard; }
    public void setFraisRetard(BigDecimal fraisRetard) { this.fraisRetard = fraisRetard; }
    public BigDecimal getFraisKilometrage() { return fraisKilometrage; }
    public void setFraisKilometrage(BigDecimal fraisKilometrage) { this.fraisKilometrage = fraisKilometrage; }
    public BigDecimal getFraisDommages() { return fraisDommages; }
    public void setFraisDommages(BigDecimal fraisDommages) { this.fraisDommages = fraisDommages; }
    public BigDecimal getFraisCarburant() { return fraisCarburant; }
    public void setFraisCarburant(BigDecimal fraisCarburant) { this.fraisCarburant = fraisCarburant; }
    public boolean isRappelEnvoye() { return rappelEnvoye; }
    public void setRappelEnvoye(boolean rappelEnvoye) { this.rappelEnvoye = rappelEnvoye; }
    public List<EtatDesLieux> getEtatsDesLieux() { return etatsDesLieux; }
    public List<TransactionEnLigne> getTransactions() { return transactions; }
    public String getEtatRetour() { return etatRetour; }
    public void setEtatRetour(String etatRetour) { this.etatRetour = etatRetour; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public LocalDateTime getCreeLe() { return creeLe; }
    public void setCreeLe(LocalDateTime creeLe) { this.creeLe = creeLe; }
    public List<Paiement> getPaiements() { return paiements; }
    public Long getVersion() { return version; }
}
