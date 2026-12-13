package com.agence.location;

import com.agence.location.service.paiement.PaiementProperties;
import com.agence.location.service.paiement.PrestatairePaiement.NotificationPrestataire;
import com.agence.location.service.paiement.StripePrestataire;
import org.junit.jupiter.api.Test;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Vérification des signatures de webhook Stripe, sans appel réseau. */
class StripePrestataireTest {

    static final String SECRET = "whsec_test_secret";

    final StripePrestataire stripe = new StripePrestataire(new PaiementProperties("stripe", "eur",
            URI.create("http://localhost/retour"), 1, new PaiementProperties.Stripe("sk_test_factice", SECRET)));

    static String evenement(String type, String id, String objet) {
        return """
                {"id": "evt_1", "object": "event", "type": "%s", "api_version": "2020-08-27", "created": 1700000000,
                 "data": {"object": {"id": "%s", "object": "%s"}}}
                """.formatted(type, id, objet);
    }

    static String signer(String corps, String secret) throws Exception {
        long t = System.currentTimeMillis() / 1000;
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        String v1 = HexFormat.of().formatHex(mac.doFinal((t + "." + corps).getBytes(StandardCharsets.UTF_8)));
        return "t=" + t + ",v1=" + v1;
    }

    @Test
    void sessionTermineeRenvoieSaReference() throws Exception {
        String corps = evenement("checkout.session.completed", "cs_test_123", "checkout.session");
        assertThat(stripe.lireNotification(corps, signer(corps, SECRET)))
                .contains(new NotificationPrestataire("cs_test_123", null));
    }

    @Test
    void annulationDEmpreinteRenvoieLIntention() throws Exception {
        String corps = evenement("payment_intent.canceled", "pi_test_456", "payment_intent");
        assertThat(stripe.lireNotification(corps, signer(corps, SECRET)))
                .contains(new NotificationPrestataire(null, "pi_test_456"));
    }

    @Test
    void evenementSansInteretIgnore() throws Exception {
        String corps = evenement("customer.created", "cus_1", "customer");
        assertThat(stripe.lireNotification(corps, signer(corps, SECRET))).isEmpty();
    }

    @Test
    void signatureInvalideRefusee() throws Exception {
        String corps = evenement("checkout.session.completed", "cs_test_123", "checkout.session");
        assertThatThrownBy(() -> stripe.lireNotification(corps, signer(corps, "whsec_autre")))
                .isInstanceOf(SecurityException.class);
    }
}
