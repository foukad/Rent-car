package com.agence.location.domain;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/** Fichier rattaché à un état des lieux : PV signé en PDF ou photo. Le contenu est dans le stockage de fichiers. */
@Entity
@Table(name = "piece_jointe")
public class PieceJointe {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    private EtatDesLieux etatDesLieux;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TypePieceJointe type;

    /** Nom du fichier tel qu'envoyé (affichage et téléchargement uniquement). */
    @Column(nullable = false, length = 150)
    private String nomOrigine;

    @Column(nullable = false, length = 80)
    private String typeContenu;

    private long taille;

    /** Clé dans le stockage (nom généré, jamais dérivé du nom d'origine). */
    @Column(nullable = false, unique = true, length = 80)
    private String cleStockage;

    @Column(nullable = false)
    private LocalDateTime ajouteLe;

    public Long getId() { return id; }
    public EtatDesLieux getEtatDesLieux() { return etatDesLieux; }
    public void setEtatDesLieux(EtatDesLieux etatDesLieux) { this.etatDesLieux = etatDesLieux; }
    public TypePieceJointe getType() { return type; }
    public void setType(TypePieceJointe type) { this.type = type; }
    public String getNomOrigine() { return nomOrigine; }
    public void setNomOrigine(String nomOrigine) { this.nomOrigine = nomOrigine; }
    public String getTypeContenu() { return typeContenu; }
    public void setTypeContenu(String typeContenu) { this.typeContenu = typeContenu; }
    public long getTaille() { return taille; }
    public void setTaille(long taille) { this.taille = taille; }
    public String getCleStockage() { return cleStockage; }
    public void setCleStockage(String cleStockage) { this.cleStockage = cleStockage; }
    public LocalDateTime getAjouteLe() { return ajouteLe; }
    public void setAjouteLe(LocalDateTime ajouteLe) { this.ajouteLe = ajouteLe; }
}
