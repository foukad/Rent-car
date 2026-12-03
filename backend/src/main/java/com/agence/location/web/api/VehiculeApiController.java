package com.agence.location.web.api;

import com.agence.location.domain.TypeVehicule;
import com.agence.location.domain.Vehicule;
import com.agence.location.service.VehiculeService;
import com.agence.location.web.api.Dtos.ReservationResumeDto;
import com.agence.location.web.api.Dtos.VehiculeDto;
import com.agence.location.service.ReservationService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/vehicules")
public class VehiculeApiController {

    private final VehiculeService vehiculeService;
    private final ReservationService reservationService;

    public VehiculeApiController(VehiculeService vehiculeService, ReservationService reservationService) {
        this.vehiculeService = vehiculeService;
        this.reservationService = reservationService;
    }

    @GetMapping
    public List<VehiculeDto> lister() {
        return vehiculeService.lister().stream().map(VehiculeDto::de).toList();
    }

    @GetMapping("/{id}")
    public VehiculeDto obtenir(@PathVariable Long id) {
        return VehiculeDto.de(vehiculeService.obtenir(id));
    }

    /** Ex. : GET /api/vehicules/disponibles?debut=2026-12-10&fin=2026-12-12&type=UTILITAIRE */
    @GetMapping("/disponibles")
    public List<VehiculeDto> disponibles(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate debut,
                                         @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fin,
                                         @RequestParam(required = false) TypeVehicule type) {
        return vehiculeService.disponibles(debut, fin, type).stream().map(VehiculeDto::de).toList();
    }

    @GetMapping("/{id}/reservations")
    public List<ReservationResumeDto> historique(@PathVariable Long id) {
        vehiculeService.obtenir(id);
        return reservationService.historiqueVehicule(id).stream().map(ReservationResumeDto::de).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public VehiculeDto creer(@Valid @RequestBody Vehicule vehicule) {
        return VehiculeDto.de(vehiculeService.creer(vehicule));
    }

    @PutMapping("/{id}")
    public VehiculeDto modifier(@PathVariable Long id, @Valid @RequestBody Vehicule vehicule) {
        return VehiculeDto.de(vehiculeService.modifier(id, vehicule));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void supprimer(@PathVariable Long id) {
        vehiculeService.supprimer(id);
    }
}
