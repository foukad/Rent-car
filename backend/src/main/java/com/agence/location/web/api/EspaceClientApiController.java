package com.agence.location.web.api;

import com.agence.location.domain.Reservation;
import com.agence.location.securite.SecuriteConfig;
import com.agence.location.service.ClientService;
import com.agence.location.service.NouvelleReservation;
import com.agence.location.service.RegleMetierException;
import com.agence.location.service.ReservationService;
import com.agence.location.service.RessourceIntrouvableException;
import com.agence.location.web.api.Dtos.ClientDto;
import com.agence.location.web.api.Dtos.ReservationDto;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

/**
 * Espace du client connecté (application mobile client). Le client est déduit du jeton :
 * il ne voit et ne modifie que ses propres réservations.
 */
@RestController
@RequestMapping("/api/moi")
@Transactional
public class EspaceClientApiController {

    public record DemandeReservation(@NotNull Long vehiculeId, @NotNull LocalDate dateDebut,
                                     @NotNull LocalDate dateFin, @Size(max = 1000) String notes) {
    }

    private final ClientService clientService;
    private final ReservationService reservationService;

    public EspaceClientApiController(ClientService clientService, ReservationService reservationService) {
        this.clientService = clientService;
        this.reservationService = reservationService;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public ClientDto profil(@AuthenticationPrincipal Jwt jwt) {
        return ClientDto.de(clientService.obtenir(clientId(jwt)));
    }

    @GetMapping("/reservations")
    @Transactional(readOnly = true)
    public List<ReservationDto> mesReservations(@AuthenticationPrincipal Jwt jwt) {
        return reservationService.historiqueClient(clientId(jwt)).stream().map(ReservationDto::de).toList();
    }

    @GetMapping("/reservations/{id}")
    @Transactional(readOnly = true)
    public ReservationDto maReservation(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return ReservationDto.de(reservationDuClient(jwt, id));
    }

    @PostMapping("/reservations")
    @ResponseStatus(HttpStatus.CREATED)
    public ReservationDto reserver(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody DemandeReservation cmd) {
        return ReservationDto.de(reservationService.reserver(new NouvelleReservation(
                clientId(jwt), cmd.vehiculeId(), cmd.dateDebut(), cmd.dateFin(), cmd.notes())));
    }

    @PostMapping("/reservations/{id}/annulation")
    public ReservationDto annuler(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        reservationDuClient(jwt, id);
        return ReservationDto.de(reservationService.annuler(id));
    }

    private Reservation reservationDuClient(Jwt jwt, Long id) {
        Reservation r = reservationService.obtenir(id);
        if (!r.getClient().getId().equals(clientId(jwt))) {
            // Même réponse qu'une réservation inexistante : on ne révèle pas les réservations des autres.
            throw new RessourceIntrouvableException("Réservation", id);
        }
        return r;
    }

    private static Long clientId(Jwt jwt) {
        Object id = jwt.getClaim(SecuriteConfig.CLAIM_CLIENT_ID);
        if (id == null) throw new RegleMetierException("Ce compte n'est rattaché à aucune fiche client.");
        return ((Number) id).longValue();
    }
}
