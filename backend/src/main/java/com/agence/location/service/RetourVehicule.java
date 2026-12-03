package com.agence.location.service;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * @param dateRetour            date de retour effective (aujourd'hui si absente)
 * @param fraisDommages         montant des dégâts constatés (0 si absent)
 * @param mettreEnMaintenance   envoie le véhicule en maintenance au lieu de le remettre en location
 */
public record RetourVehicule(
        @NotNull @PositiveOrZero Integer kmRetour,
        LocalDate dateRetour,
        @PositiveOrZero BigDecimal fraisDommages,
        @Size(max = 1000) String etatRetour,
        boolean mettreEnMaintenance) {
}
