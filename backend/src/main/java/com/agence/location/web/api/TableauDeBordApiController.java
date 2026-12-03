package com.agence.location.web.api;

import com.agence.location.service.TableauDeBord;
import com.agence.location.service.TableauDeBordService;
import com.agence.location.web.api.Dtos.ReservationResumeDto;
import com.agence.location.web.api.Dtos.TableauDeBordDto;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class TableauDeBordApiController {

    private final TableauDeBordService service;

    public TableauDeBordApiController(TableauDeBordService service) {
        this.service = service;
    }

    @GetMapping("/api/tableau-de-bord")
    @Transactional(readOnly = true)
    public TableauDeBordDto tableauDeBord() {
        TableauDeBord t = service.calculer();
        return new TableauDeBordDto(t.vehiculesTotal(), t.vehiculesDisponibles(), t.vehiculesLoues(),
                t.vehiculesMaintenance(), t.locationsEnCours(), t.reservationsAVenir(),
                t.chiffreAffairesMois(), t.tauxOccupation(),
                t.departsDuJour().stream().map(ReservationResumeDto::de).toList(),
                t.retoursAttendus().stream().map(ReservationResumeDto::de).toList());
    }
}
