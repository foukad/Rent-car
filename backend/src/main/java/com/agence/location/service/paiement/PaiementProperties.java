package com.agence.location.service.paiement;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.net.URI;

/**
 * @param prestataire               « simulation » (défaut : paiement accepté immédiatement, sans carte) ou « stripe »
 * @param devise                    code ISO 4217 en minuscules
 * @param urlRetour                 page affichée après le paiement chez le prestataire
 * @param preautorisationJoursAvant la caution peut être pré-autorisée au plus tôt N jours avant le départ
 *                                  (une empreinte bancaire n'est valable que 7 jours chez Stripe)
 * @param stripe                    clés Stripe (mode test : sk_test_… / whsec_…)
 */
@ConfigurationProperties(prefix = "location.paiement")
public record PaiementProperties(String prestataire, String devise, URI urlRetour, Integer preautorisationJoursAvant,
                                 Stripe stripe) {

    public record Stripe(String cleSecrete, String secretWebhook) {
    }

    public PaiementProperties {
        if (prestataire == null || prestataire.isBlank()) prestataire = "simulation";
        if (devise == null || devise.isBlank()) devise = "eur";
        if (urlRetour == null) urlRetour = URI.create("http://localhost:8080/paiement-termine.html");
        if (preautorisationJoursAvant == null) preautorisationJoursAvant = 1;
        if (stripe == null) stripe = new Stripe(null, null);
    }
}
