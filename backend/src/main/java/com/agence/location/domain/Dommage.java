package com.agence.location.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

/** Dommage relevé lors d'un état des lieux (rayure, choc, jante, pare-brise…). */
@Embeddable
public class Dommage {

    /** Partie du véhicule : « Pare-chocs avant », « Portière arrière gauche »… */
    @Column(nullable = false, length = 80)
    private String zone;

    @Column(length = 255)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private GraviteDommage gravite = GraviteDommage.LEGER;

    /** Au retour : dommage absent de l'état des lieux de départ, donc imputable à la location. */
    @Column(nullable = false)
    private boolean nouveau;

    public Dommage() {
    }

    public Dommage(String zone, String description, GraviteDommage gravite, boolean nouveau) {
        this.zone = zone;
        this.description = description;
        this.gravite = gravite == null ? GraviteDommage.LEGER : gravite;
        this.nouveau = nouveau;
    }

    public String getZone() { return zone; }
    public void setZone(String zone) { this.zone = zone; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public GraviteDommage getGravite() { return gravite; }
    public void setGravite(GraviteDommage gravite) { this.gravite = gravite; }
    public boolean isNouveau() { return nouveau; }
    public void setNouveau(boolean nouveau) { this.nouveau = nouveau; }
}
