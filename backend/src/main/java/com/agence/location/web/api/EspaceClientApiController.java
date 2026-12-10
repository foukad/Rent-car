package com.agence.location.web.api;

import com.agence.location.domain.Reservation;
import com.agence.location.securite.SecuriteConfig;
import com.agence.location.service.ClientService;
import com.agence.location.service.NouvelleReservation;
import com.agence.location.service.RegleMetierException;
import com.agence.location.service.ReservationService;
import com.agence.location.service.RessourceIntrouvableException;
import com.agence.location.repository.TransactionEnLigneRepository;
import com.agence.location.service.EtatDesLieuxService;
import com.agence.location.service.fichier.LiensFichiers;
import com.agence.location.service.notification.NotificationService;
import com.agence.location.service.paiement.PaiementEnLigneService;
import com.agence.location.web.api.Dtos.ClientDto;
import com.agence.location.web.api.Dtos.CompteurDto;
import com.agence.location.web.api.Dtos.LienDto;
import com.agence.location.web.api.Dtos.NotificationDto;
import com.agence.location.web.api.Dtos.TransactionDto;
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
    private final PaiementEnLigneService paiements;
    private final EtatDesLieuxService etatsDesLieux;
    private final NotificationService notifications;
    private final TransactionEnLigneRepository transactions;
    private final LiensFichiers liens;

    public EspaceClientApiController(ClientService clientService, ReservationService reservationService,
                                     PaiementEnLigneService paiements, EtatDesLieuxService etatsDesLieux,
                                     NotificationService notifications, TransactionEnLigneRepository transactions,
                                     LiensFichiers liens) {
        this.clientService = clientService;
        this.reservationService = reservationService;
        this.paiements = paiements;
        this.etatsDesLieux = etatsDesLieux;
        this.notifications = notifications;
        this.transactions = transactions;
        this.liens = liens;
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

    /** Paiement en ligne du reste à payer : renvoie la page de paiement à ouvrir. */
    @PostMapping("/reservations/{id}/paiement-en-ligne")
    @ResponseStatus(HttpStatus.CREATED)
    public TransactionDto payer(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        reservationDuClient(jwt, id);
        return TransactionDto.de(paiements.payer(id, null));
    }

    /** Empreinte bancaire pour la caution (montant bloqué, non débité). */
    @PostMapping("/reservations/{id}/caution/preautorisation")
    @ResponseStatus(HttpStatus.CREATED)
    public TransactionDto preautoriserCaution(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        reservationDuClient(jwt, id);
        return TransactionDto.de(paiements.preautoriserCaution(id));
    }

    /** À appeler au retour de la page de paiement pour connaître le résultat sans attendre. */
    @PostMapping("/transactions/{id}/actualisation")
    public TransactionDto actualiser(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        var t = transactions.findById(id).orElseThrow(() -> new RessourceIntrouvableException("Transaction", id));
        reservationDuClient(jwt, t.getReservation().getId());
        return TransactionDto.de(paiements.actualiser(id));
    }

    /** Lien temporaire vers le PV ou une photo d'un état des lieux de sa location. */
    @GetMapping("/reservations/{id}/pieces/{pieceId}/lien")
    @Transactional(readOnly = true)
    public LienDto lienPiece(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id, @PathVariable Long pieceId) {
        reservationDuClient(jwt, id);
        if (!etatsDesLieux.piece(pieceId).getEtatDesLieux().getReservation().getId().equals(id)) {
            throw new RessourceIntrouvableException("Pièce jointe", pieceId);
        }
        return EtatDesLieuxApiController.lienSigne(liens, pieceId);
    }

    @GetMapping("/notifications")
    @Transactional(readOnly = true)
    public List<NotificationDto> mesNotifications(@AuthenticationPrincipal Jwt jwt) {
        return notifications.duClient(clientId(jwt)).stream().map(NotificationDto::de).toList();
    }

    @GetMapping("/notifications/non-lues")
    @Transactional(readOnly = true)
    public CompteurDto notificationsNonLues(@AuthenticationPrincipal Jwt jwt) {
        return new CompteurDto(notifications.nonLuesClient(clientId(jwt)));
    }

    @PostMapping("/notifications/{id}/lue")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void marquerLue(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        notifications.marquerLue(id, clientId(jwt));
    }

    @PostMapping("/notifications/lues")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void toutMarquerLu(@AuthenticationPrincipal Jwt jwt) {
        notifications.toutMarquerLu(clientId(jwt));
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
