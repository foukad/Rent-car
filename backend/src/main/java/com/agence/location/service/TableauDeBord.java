package com.agence.location.service;

import com.agence.location.domain.Reservation;

import java.math.BigDecimal;
import java.util.List;

public record TableauDeBord(
        long vehiculesTotal,
        long vehiculesDisponibles,
        long vehiculesLoues,
        long vehiculesMaintenance,
        long locationsEnCours,
        long reservationsAVenir,
        BigDecimal chiffreAffairesMois,
        int tauxOccupation,
        List<Reservation> departsDuJour,
        List<Reservation> retoursAttendus) {
}
