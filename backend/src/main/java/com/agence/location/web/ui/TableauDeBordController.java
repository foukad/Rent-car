package com.agence.location.web.ui;

import com.agence.location.service.TableauDeBordService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

@Controller
public class TableauDeBordController {

    private static final DateTimeFormatter FORMAT_JOUR = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.FRENCH);

    private final TableauDeBordService service;

    public TableauDeBordController(TableauDeBordService service) {
        this.service = service;
    }

    @GetMapping("/")
    public String accueil(Model model) {
        model.addAttribute("tdb", service.calculer());
        model.addAttribute("dateDuJour", LocalDate.now().format(FORMAT_JOUR));
        return "tableau-de-bord";
    }
}
