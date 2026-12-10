package com.agence.location.web.api;

import com.agence.location.service.paiement.PaiementEnLigneService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * Notifications serveur à serveur du prestataire de paiement (Stripe : endpoint de webhook à déclarer
 * dans le tableau de bord, événements checkout.session.* et payment_intent.*). Public, mais signé.
 */
@RestController
@RequestMapping("/api/paiements/webhook")
public class WebhookPaiementController {

    private static final Logger log = LoggerFactory.getLogger(WebhookPaiementController.class);

    private final PaiementEnLigneService paiements;

    public WebhookPaiementController(PaiementEnLigneService paiements) {
        this.paiements = paiements;
    }

    @PostMapping
    public ResponseEntity<Void> recevoir(@RequestBody String corps,
                                         @RequestHeader(name = "Stripe-Signature", required = false) String signature) {
        try {
            paiements.traiterNotification(corps, signature);
            return ResponseEntity.ok().build();
        } catch (SecurityException e) {
            log.warn("Webhook de paiement refusé : {}", e.getMessage());
            return ResponseEntity.badRequest().build();
        }
    }
}
