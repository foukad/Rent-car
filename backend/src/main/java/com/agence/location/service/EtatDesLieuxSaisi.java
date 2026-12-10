package com.agence.location.service;

import com.agence.location.domain.Proprete;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * État des lieux de départ saisi à la remise des clés.
 *
 * @param kilometrage  compteur relevé (au moins le kilométrage connu du véhicule)
 * @param carburant    jauge en huitièmes : 0 = vide, 8 = plein
 */
public record EtatDesLieuxSaisi(
        @NotNull @PositiveOrZero Integer kilometrage,
        @NotNull @Min(0) @Max(8) Integer carburant,
        Proprete proprete,
        @Valid @Size(max = 50) List<DommageSaisi> dommages,
        @Size(max = 1000) String observations) {
}
