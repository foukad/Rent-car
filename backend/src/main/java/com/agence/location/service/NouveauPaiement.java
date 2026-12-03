package com.agence.location.service;

import com.agence.location.domain.ModePaiement;
import com.agence.location.domain.TypePaiement;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record NouveauPaiement(
        @NotNull @Positive BigDecimal montant,
        @NotNull ModePaiement mode,
        @NotNull TypePaiement type,
        @Size(max = 255) String commentaire) {
}
