package com.agence.location.web.ui;

import com.agence.location.domain.Carburant;
import com.agence.location.domain.StatutVehicule;
import com.agence.location.domain.TypeVehicule;
import com.agence.location.domain.Vehicule;
import com.agence.location.service.RegleMetierException;
import com.agence.location.service.ReservationService;
import com.agence.location.service.VehiculeService;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/vehicules")
public class VehiculeController {

    private final VehiculeService vehiculeService;
    private final ReservationService reservationService;

    public VehiculeController(VehiculeService vehiculeService, ReservationService reservationService) {
        this.vehiculeService = vehiculeService;
        this.reservationService = reservationService;
    }

    @ModelAttribute
    public void referentiels(Model model) {
        model.addAttribute("types", TypeVehicule.values());
        model.addAttribute("carburants", Carburant.values());
        model.addAttribute("statuts", StatutVehicule.values());
    }

    @GetMapping
    public String lister(Model model) {
        model.addAttribute("vehicules", vehiculeService.lister());
        return "vehicules/liste";
    }

    @GetMapping("/{id}")
    public String fiche(@PathVariable Long id, Model model) {
        model.addAttribute("vehicule", vehiculeService.obtenir(id));
        model.addAttribute("reservations", reservationService.historiqueVehicule(id));
        return "vehicules/fiche";
    }

    @GetMapping("/nouveau")
    public String nouveau(Model model) {
        model.addAttribute("vehicule", new Vehicule());
        return "vehicules/formulaire";
    }

    @GetMapping("/{id}/modifier")
    public String modifier(@PathVariable Long id, Model model) {
        model.addAttribute("vehicule", vehiculeService.obtenir(id));
        return "vehicules/formulaire";
    }

    @PostMapping
    public String enregistrer(@Valid @ModelAttribute("vehicule") Vehicule vehicule, BindingResult erreurs,
                              Model model, RedirectAttributes redirect) {
        if (erreurs.hasErrors()) {
            return "vehicules/formulaire";
        }
        try {
            Vehicule v = vehicule.getId() == null
                    ? vehiculeService.creer(vehicule)
                    : vehiculeService.modifier(vehicule.getId(), vehicule);
            redirect.addFlashAttribute("succes", "Véhicule " + v.getImmatriculation() + " enregistré.");
            return "redirect:/vehicules/" + v.getId();
        } catch (RegleMetierException e) {
            model.addAttribute("erreur", e.getMessage());
            return "vehicules/formulaire";
        }
    }

    @PostMapping("/{id}/supprimer")
    public String supprimer(@PathVariable Long id, RedirectAttributes redirect) {
        vehiculeService.supprimer(id);
        redirect.addFlashAttribute("succes", "Véhicule retiré de la flotte.");
        return "redirect:/vehicules";
    }
}
