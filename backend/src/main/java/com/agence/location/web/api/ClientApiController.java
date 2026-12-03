package com.agence.location.web.api;

import com.agence.location.domain.Client;
import com.agence.location.service.ClientService;
import com.agence.location.service.ReservationService;
import com.agence.location.web.api.Dtos.ClientDto;
import com.agence.location.web.api.Dtos.ReservationResumeDto;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/clients")
public class ClientApiController {

    private final ClientService clientService;
    private final ReservationService reservationService;

    public ClientApiController(ClientService clientService, ReservationService reservationService) {
        this.clientService = clientService;
        this.reservationService = reservationService;
    }

    @GetMapping
    public List<ClientDto> rechercher(@RequestParam(required = false) String q) {
        return clientService.rechercher(q).stream().map(ClientDto::de).toList();
    }

    @GetMapping("/{id}")
    public ClientDto obtenir(@PathVariable Long id) {
        return ClientDto.de(clientService.obtenir(id));
    }

    @GetMapping("/{id}/reservations")
    public List<ReservationResumeDto> historique(@PathVariable Long id) {
        clientService.obtenir(id);
        return reservationService.historiqueClient(id).stream().map(ReservationResumeDto::de).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ClientDto creer(@Valid @RequestBody Client client) {
        return ClientDto.de(clientService.creer(client));
    }

    @PutMapping("/{id}")
    public ClientDto modifier(@PathVariable Long id, @Valid @RequestBody Client client) {
        return ClientDto.de(clientService.modifier(id, client));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void supprimer(@PathVariable Long id) {
        clientService.supprimer(id);
    }
}
