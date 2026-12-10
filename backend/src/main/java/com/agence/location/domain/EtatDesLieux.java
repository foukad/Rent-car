package com.agence.location.domain;

import jakarta.persistence.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * État des lieux contradictoire réalisé à la remise des clés (DEPART) et à la restitution (RETOUR).
 * Un seul état des lieux par moment et par location.
 */
@Entity
@Table(name = "etat_des_lieux", uniqueConstraints =
        @UniqueConstraint(name = "uk_edl_reservation_moment", columnNames = {"reservation_id", "moment"}))
public class EtatDesLieux {

    /** Le niveau de carburant (ou de charge) est relevé en huitièmes, comme sur une jauge. */
    public static final int CARBURANT_PLEIN = 8;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    private Reservation reservation;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private MomentEtatDesLieux moment;

    @Column(nullable = false)
    private Integer kilometrage;

    /** 0 = vide, 8 = plein. */
    @Column(nullable = false)
    private Integer carburant;

    @Enumerated(EnumType.STRING)
    @Column(length = 10)
    private Proprete proprete;

    @ElementCollection
    @CollectionTable(name = "etat_des_lieux_dommage", joinColumns = @JoinColumn(name = "etat_des_lieux_id"))
    @OrderColumn(name = "ordre")
    private List<Dommage> dommages = new ArrayList<>();

    @Column(length = 1000)
    private String observations;

    @Column(nullable = false)
    private LocalDateTime realiseLe;

    /** Email de la personne de l'agence qui a réalisé l'état des lieux. */
    @Column(length = 120)
    private String realisePar;

    @OneToMany(mappedBy = "etatDesLieux", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("ajouteLe ASC")
    private List<PieceJointe> pieces = new ArrayList<>();

    public Optional<PieceJointe> getPv() {
        return pieces.stream().filter(p -> p.getType() == TypePieceJointe.PV_PDF).findFirst();
    }

    public List<PieceJointe> getPhotos() {
        return pieces.stream().filter(p -> p.getType() == TypePieceJointe.PHOTO).toList();
    }

    public long getNombreDommagesNouveaux() {
        return dommages.stream().filter(Dommage::isNouveau).count();
    }

    public void ajouterPiece(PieceJointe piece) {
        piece.setEtatDesLieux(this);
        pieces.add(piece);
    }

    public Long getId() { return id; }
    public Reservation getReservation() { return reservation; }
    public void setReservation(Reservation reservation) { this.reservation = reservation; }
    public MomentEtatDesLieux getMoment() { return moment; }
    public void setMoment(MomentEtatDesLieux moment) { this.moment = moment; }
    public Integer getKilometrage() { return kilometrage; }
    public void setKilometrage(Integer kilometrage) { this.kilometrage = kilometrage; }
    public Integer getCarburant() { return carburant; }
    public void setCarburant(Integer carburant) { this.carburant = carburant; }
    public Proprete getProprete() { return proprete; }
    public void setProprete(Proprete proprete) { this.proprete = proprete; }
    public List<Dommage> getDommages() { return dommages; }
    public void setDommages(List<Dommage> dommages) { this.dommages = dommages; }
    public String getObservations() { return observations; }
    public void setObservations(String observations) { this.observations = observations; }
    public LocalDateTime getRealiseLe() { return realiseLe; }
    public void setRealiseLe(LocalDateTime realiseLe) { this.realiseLe = realiseLe; }
    public String getRealisePar() { return realisePar; }
    public void setRealisePar(String realisePar) { this.realisePar = realisePar; }
    public List<PieceJointe> getPieces() { return pieces; }
}
