package com.agence.location.web.ui;

import com.agence.location.domain.*;
import com.agence.location.service.*;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.LocalDate;
import java.util.List;

@Controller
@RequestMapping("/reservations")
public class ReservationController {

    private final ReservationService reservationService;
    private final VehiculeService vehiculeService;
    private final ClientService clientService;
    private final EtatDesLieuxService etatDesLieuxService;

    public ReservationController(ReservationService reservationService, VehiculeService vehiculeService,
                                 ClientService clientService, EtatDesLieuxService etatDesLieuxService) {
        this.etatDesLieuxService = etatDesLieuxService;
        this.reservationService = reservationService;
        this.vehiculeService = vehiculeService;
        this.clientService = clientService;
    }

    @GetMapping
    public String lister(@RequestParam(required = false) StatutReservation statut, Model model) {
        model.addAttribute("reservations", reservationService.lister(statut));
        model.addAttribute("statuts", StatutReservation.values());
        model.addAttribute("statutFiltre", statut);
        return "reservations/liste";
    }

    /**
     * Étape 1 : choisir la période (et le type) pour voir les véhicules libres.
     * Étape 2 : choisir le véhicule et le client, puis valider.
     */
    @GetMapping("/nouvelle")
    public String nouvelle(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate debut,
                           @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fin,
                           @RequestParam(required = false) TypeVehicule type,
                           @RequestParam(required = false) Long clientId,
                           @RequestParam(required = false) Long vehiculeId,
                           Model model) {
        LocalDate d = debut != null ? debut : LocalDate.now();
        LocalDate f = fin != null ? fin : d.plusDays(1);
        model.addAttribute("debut", d);
        model.addAttribute("fin", f);
        model.addAttribute("type", type);
        model.addAttribute("types", TypeVehicule.values());
        model.addAttribute("clients", clientService.rechercher(null));
        model.addAttribute("clientId", clientId);
        model.addAttribute("vehiculeId", vehiculeId);
        try {
            model.addAttribute("vehicules", debut != null ? vehiculeService.disponibles(d, f, type) : List.of());
            model.addAttribute("recherche", debut != null);
        } catch (RegleMetierException e) {
            model.addAttribute("vehicules", List.of());
            model.addAttribute("erreur", e.getMessage());
        }
        return "reservations/nouvelle";
    }

    @PostMapping
    public String reserver(@Valid NouvelleReservation cmd, BindingResult erreurs, RedirectAttributes redirect) {
        if (erreurs.hasErrors()) {
            redirect.addFlashAttribute("erreur", "Choisissez un client, un véhicule et des dates.");
            return redirectionNouvelle(cmd);
        }
        try {
            Reservation r = reservationService.reserver(cmd);
            redirect.addFlashAttribute("succes", "Réservation " + r.getReference() + " créée.");
            return "redirect:/reservations/" + r.getId();
        } catch (RegleMetierException e) {
            redirect.addFlashAttribute("erreur", e.getMessage());
            return redirectionNouvelle(cmd);
        }
    }

    @GetMapping("/{id}")
    public String fiche(@PathVariable Long id, Model model) {
        Reservation r = reservationService.obtenir(id);
        model.addAttribute("r", r);
        model.addAttribute("modes", ModePaiement.values());
        model.addAttribute("typesPaiement", TypePaiement.saisissables());
        model.addAttribute("aujourdhui", LocalDate.now());
        return "reservations/fiche";
    }

    @PostMapping("/{id}/depart")
    public String demarrer(@PathVariable Long id, RedirectAttributes redirect) {
        return action(id, redirect, () -> reservationService.demarrer(id), "Départ enregistré : bonne route !");
    }

    @PostMapping("/{id}/retour")
    public String cloturer(@PathVariable Long id, @Valid RetourVehicule cmd, BindingResult erreurs,
                           RedirectAttributes redirect) {
        if (erreurs.hasErrors()) {
            redirect.addFlashAttribute("erreur", "Le kilométrage de retour est obligatoire et les montants doivent être positifs.");
            return "redirect:/reservations/" + id;
        }
        return action(id, redirect, () -> reservationService.cloturer(id, cmd), "Retour enregistré, location clôturée.");
    }

    @PostMapping("/{id}/annulation")
    public String annuler(@PathVariable Long id, RedirectAttributes redirect) {
        return action(id, redirect, () -> reservationService.annuler(id), "Réservation annulée.");
    }

    @PostMapping("/{id}/paiements")
    public String payer(@PathVariable Long id, @Valid NouveauPaiement cmd, BindingResult erreurs,
                        RedirectAttributes redirect) {
        if (erreurs.hasErrors()) {
            redirect.addFlashAttribute("erreur", "Indiquez un montant positif, un mode et un type de paiement.");
            return "redirect:/reservations/" + id;
        }
        return action(id, redirect, () -> reservationService.enregistrerPaiement(id, cmd), "Paiement enregistré.");
    }

    /** Dépôt du PV d'état des lieux signé (PDF) depuis le back-office. */
    @PostMapping("/{id}/etats-des-lieux/{moment}/pv")
    public String deposerPv(@PathVariable Long id, @PathVariable MomentEtatDesLieux moment,
                            @RequestParam("fichier") MultipartFile fichier, RedirectAttributes redirect) {
        return action(id, redirect, () -> {
            try {
                etatDesLieuxService.ajouterPiece(id, moment, TypePieceJointe.PV_PDF, fichier.getOriginalFilename(), fichier.getBytes());
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }, "PV d'état des lieux enregistré.");
    }

    private String action(Long id, RedirectAttributes redirect, Runnable operation, String messageSucces) {
        try {
            operation.run();
            redirect.addFlashAttribute("succes", messageSucces);
        } catch (RegleMetierException e) {
            redirect.addFlashAttribute("erreur", e.getMessage());
        }
        return "redirect:/reservations/" + id;
    }

    private static String redirectionNouvelle(NouvelleReservation cmd) {
        StringBuilder url = new StringBuilder("redirect:/reservations/nouvelle?");
        if (cmd.dateDebut() != null) url.append("debut=").append(cmd.dateDebut()).append('&');
        if (cmd.dateFin() != null) url.append("fin=").append(cmd.dateFin()).append('&');
        if (cmd.clientId() != null) url.append("clientId=").append(cmd.clientId()).append('&');
        return url.toString();
    }
}
