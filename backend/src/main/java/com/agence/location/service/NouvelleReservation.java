package com.agence.location.service;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record NouvelleReservation(
        @NotNull Long clientId,
        @NotNull Long vehiculeId,
        @NotNull LocalDate dateDebut,
        @NotNull LocalDate dateFin,
        @Size(max = 1000) String notes) {
}
