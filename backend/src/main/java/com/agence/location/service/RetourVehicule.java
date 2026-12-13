package com.agence.location.service;

import com.agence.location.domain.Proprete;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Retour du véhicule et état des lieux de retour.
 *
 * @param dateRetour            date de retour effective (aujourd'hui si absente)
 * @param fraisDommages         montant des dégâts constatés (0 si absent)
 * @param etatRetour            observations générales
 * @param mettreEnMaintenance   envoie le véhicule en maintenance au lieu de le remettre en location
 * @param carburant             jauge au retour en huitièmes (si absente : pas d'état des lieux détaillé)
 * @param proprete              propreté constatée au retour
 * @param dommages              dommages relevés au retour ; {@code nouveau = true} pour ceux absents au départ
 */
public record RetourVehicule(
        @NotNull @PositiveOrZero Integer kmRetour,
        LocalDate dateRetour,
        @PositiveOrZero BigDecimal fraisDommages,
        @Size(max = 1000) String etatRetour,
        boolean mettreEnMaintenance,
        @Min(0) @Max(8) Integer carburant,
        Proprete proprete,
        @Valid @Size(max = 50) List<DommageSaisi> dommages) {

    /** Retour simple, sans état des lieux détaillé (back-office web). */
    public RetourVehicule(Integer kmRetour, LocalDate dateRetour, BigDecimal fraisDommages, String etatRetour,
                          boolean mettreEnMaintenance) {
        this(kmRetour, dateRetour, fraisDommages, etatRetour, mettreEnMaintenance, null, null, null);
    }
}
