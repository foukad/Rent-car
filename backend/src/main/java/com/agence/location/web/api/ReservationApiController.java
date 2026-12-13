package com.agence.location.web.api;

import com.agence.location.domain.StatutReservation;
import com.agence.location.service.*;
import com.agence.location.web.api.Dtos.PaiementDto;
import com.agence.location.web.api.Dtos.ReservationDto;
import com.agence.location.web.api.Dtos.ReservationResumeDto;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/reservations")
@Transactional
public class ReservationApiController {

    private final ReservationService reservationService;

    public ReservationApiController(ReservationService reservationService) {
        this.reservationService = reservationService;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public List<ReservationResumeDto> lister(@RequestParam(required = false) StatutReservation statut) {
        return reservationService.lister(statut).stream().map(ReservationResumeDto::de).toList();
    }

    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    public ReservationDto obtenir(@PathVariable Long id) {
        return ReservationDto.de(reservationService.obtenir(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ReservationDto reserver(@Valid @RequestBody NouvelleReservation cmd) {
        return ReservationDto.de(reservationService.reserver(cmd));
    }

    /** Remise des clés au client, avec l'état des lieux de départ (corps facultatif). */
    @PostMapping("/{id}/depart")
    public ReservationDto demarrer(@PathVariable Long id, @Valid @RequestBody(required = false) EtatDesLieuxSaisi edl,
                                   @AuthenticationPrincipal Jwt jwt) {
        return ReservationDto.de(reservationService.demarrer(id, edl, jwt.getSubject()));
    }

    /** Retour du véhicule, état des lieux de retour et calcul des frais. */
    @PostMapping("/{id}/retour")
    public ReservationDto cloturer(@PathVariable Long id, @Valid @RequestBody RetourVehicule cmd,
                                   @AuthenticationPrincipal Jwt jwt) {
        return ReservationDto.de(reservationService.cloturer(id, cmd, jwt.getSubject()));
    }

    @PostMapping("/{id}/annulation")
    public ReservationDto annuler(@PathVariable Long id) {
        return ReservationDto.de(reservationService.annuler(id));
    }

    @PostMapping("/{id}/paiements")
    @ResponseStatus(HttpStatus.CREATED)
    public PaiementDto payer(@PathVariable Long id, @Valid @RequestBody NouveauPaiement cmd) {
        return PaiementDto.de(reservationService.enregistrerPaiement(id, cmd));
    }
}
