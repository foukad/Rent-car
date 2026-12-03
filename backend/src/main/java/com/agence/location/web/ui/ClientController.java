package com.agence.location.web.ui;

import com.agence.location.domain.Client;
import com.agence.location.service.ClientService;
import com.agence.location.service.RegleMetierException;
import com.agence.location.service.ReservationService;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/clients")
public class ClientController {

    private final ClientService clientService;
    private final ReservationService reservationService;

    public ClientController(ClientService clientService, ReservationService reservationService) {
        this.clientService = clientService;
        this.reservationService = reservationService;
    }

    @GetMapping
    public String lister(@RequestParam(required = false) String q, Model model) {
        model.addAttribute("clients", clientService.rechercher(q));
        model.addAttribute("q", q);
        return "clients/liste";
    }

    @GetMapping("/{id}")
    public String fiche(@PathVariable Long id, Model model) {
        model.addAttribute("client", clientService.obtenir(id));
        model.addAttribute("reservations", reservationService.historiqueClient(id));
        return "clients/fiche";
    }

    @GetMapping("/nouveau")
    public String nouveau(Model model) {
        model.addAttribute("client", new Client());
        return "clients/formulaire";
    }

    @GetMapping("/{id}/modifier")
    public String modifier(@PathVariable Long id, Model model) {
        model.addAttribute("client", clientService.obtenir(id));
        return "clients/formulaire";
    }

    @PostMapping
    public String enregistrer(@Valid @ModelAttribute("client") Client client, BindingResult erreurs,
                              Model model, RedirectAttributes redirect) {
        if (erreurs.hasErrors()) {
            return "clients/formulaire";
        }
        try {
            Client c = client.getId() == null
                    ? clientService.creer(client)
                    : clientService.modifier(client.getId(), client);
            redirect.addFlashAttribute("succes", "Client " + c.getNomComplet() + " enregistré.");
            return "redirect:/clients/" + c.getId();
        } catch (RegleMetierException e) {
            model.addAttribute("erreur", e.getMessage());
            return "clients/formulaire";
        }
    }

    @PostMapping("/{id}/supprimer")
    public String supprimer(@PathVariable Long id, RedirectAttributes redirect) {
        clientService.supprimer(id);
        redirect.addFlashAttribute("succes", "Client supprimé.");
        return "redirect:/clients";
    }
}
