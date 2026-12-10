package com.agence.location.web.api;

import com.agence.location.service.paiement.PaiementEnLigneService;
import com.agence.location.web.api.Dtos.TransactionDto;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;

/** Paiement en ligne et caution par empreinte bancaire, côté agence. */
@RestController
@RequestMapping("/api")
@Validated
public class PaiementApiController {

    /** @param montant facultatif : par défaut tout le reste à payer */
    public record DemandePaiementEnLigne(@Positive BigDecimal montant) {
    }

    /** @param retenue montant à débiter sur l'empreinte ; 0 libère toute la caution */
    public record RegularisationCaution(@PositiveOrZero BigDecimal retenue) {
    }

    private final PaiementEnLigneService paiements;

    public PaiementApiController(PaiementEnLigneService paiements) {
        this.paiements = paiements;
    }

    /** Lien de paiement à ouvrir sur le téléphone de l'agence ou à transmettre au client. */
    @PostMapping("/reservations/{id}/paiement-en-ligne")
    @ResponseStatus(HttpStatus.CREATED)
    public TransactionDto payer(@PathVariable Long id, @RequestBody(required = false) @Validated DemandePaiementEnLigne cmd) {
        return TransactionDto.de(paiements.payer(id, cmd == null ? null : cmd.montant()));
    }

    @PostMapping("/reservations/{id}/caution/preautorisation")
    @ResponseStatus(HttpStatus.CREATED)
    public TransactionDto preautoriser(@PathVariable Long id) {
        return TransactionDto.de(paiements.preautoriserCaution(id));
    }

    @PostMapping("/reservations/{id}/caution/regularisation")
    public TransactionDto regulariser(@PathVariable Long id, @RequestBody @Validated RegularisationCaution cmd) {
        return TransactionDto.de(paiements.regulariserCaution(id, cmd.retenue()));
    }

    @PostMapping("/transactions/{id}/actualisation")
    public TransactionDto actualiser(@PathVariable Long id) {
        return TransactionDto.de(paiements.actualiser(id));
    }
}
