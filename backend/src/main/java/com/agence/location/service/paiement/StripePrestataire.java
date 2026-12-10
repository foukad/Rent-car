package com.agence.location.service.paiement;

import com.stripe.StripeClient;
import com.stripe.exception.EventDataObjectDeserializationException;
import com.stripe.exception.SignatureVerificationException;
import com.stripe.exception.StripeException;
import com.stripe.model.Event;
import com.stripe.model.HasId;
import com.stripe.model.PaymentIntent;
import com.stripe.model.StripeObject;
import com.stripe.model.checkout.Session;
import com.stripe.param.PaymentIntentCaptureParams;
import com.stripe.param.checkout.SessionCreateParams;
import com.stripe.param.checkout.SessionRetrieveParams;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.Set;

/**
 * Paiement par Stripe Checkout (page de paiement hébergée par Stripe : la carte ne transite jamais par nos serveurs).
 * La caution utilise {@code capture_method=manual} : le montant est bloqué sur la carte, puis capturé en tout
 * ou partie au retour, ou libéré.
 *
 * <p>Activé par {@code location.paiement.prestataire=stripe}. En mode test, utilisez une clé {@code sk_test_…}
 * et la carte 4242 4242 4242 4242.
 */
@Component
@ConditionalOnProperty(prefix = "location.paiement", name = "prestataire", havingValue = "stripe")
public class StripePrestataire implements PrestatairePaiement {

    private static final Set<String> EVENEMENTS_SESSION = Set.of(
            "checkout.session.completed", "checkout.session.expired",
            "checkout.session.async_payment_succeeded", "checkout.session.async_payment_failed");
    private static final Set<String> EVENEMENTS_INTENTION = Set.of(
            "payment_intent.succeeded", "payment_intent.canceled",
            "payment_intent.amount_capturable_updated", "payment_intent.payment_failed");

    private final StripeClient stripe;
    private final String secretWebhook;

    public StripePrestataire(PaiementProperties props) {
        String cle = props.stripe().cleSecrete();
        if (cle == null || cle.isBlank()) {
            throw new IllegalStateException("location.paiement.stripe.cle-secrete (STRIPE_SECRET_KEY) est obligatoire avec le prestataire stripe.");
        }
        // Les nouvelles tentatives automatiques réutilisent la même clé d'idempotence : pas de double paiement.
        this.stripe = StripeClient.builder().setApiKey(cle).setMaxNetworkRetries(2).build();
        this.secretWebhook = props.stripe().secretWebhook();
    }

    @Override
    public String code() {
        return "stripe";
    }

    @Override
    public SessionPaiement creerSession(DemandePaiement d) {
        SessionCreateParams.Builder params = SessionCreateParams.builder()
                .setMode(SessionCreateParams.Mode.PAYMENT)
                .setLocale(SessionCreateParams.Locale.FR)
                .setClientReferenceId(String.valueOf(d.transactionId()))
                .putMetadata("transaction", String.valueOf(d.transactionId()))
                .putMetadata("reservation", d.referenceReservation())
                .setSuccessUrl(d.urlRetour() + "?statut=succes&session={CHECKOUT_SESSION_ID}")
                .setCancelUrl(d.urlRetour() + "?statut=abandon")
                .addLineItem(SessionCreateParams.LineItem.builder()
                        .setQuantity(1L)
                        .setPriceData(SessionCreateParams.LineItem.PriceData.builder()
                                .setCurrency(d.devise())
                                .setUnitAmount(enCentimes(d.montant()))
                                .setProductData(SessionCreateParams.LineItem.PriceData.ProductData.builder()
                                        .setName(d.libelle())
                                        .build())
                                .build())
                        .build());
        SessionCreateParams.PaymentIntentData.Builder intention = SessionCreateParams.PaymentIntentData.builder()
                .setDescription(d.libelle())
                .putMetadata("transaction", String.valueOf(d.transactionId()))
                .putMetadata("reservation", d.referenceReservation());
        if (d.captureDifferee()) {
            intention.setCaptureMethod(SessionCreateParams.PaymentIntentData.CaptureMethod.MANUAL);
        }
        params.setPaymentIntentData(intention.build());
        if (d.emailClient() != null) params.setCustomerEmail(d.emailClient());

        try {
            Session s = stripe.v1().checkout().sessions().create(params.build());
            return new SessionPaiement(s.getId(), s.getUrl(), null);
        } catch (StripeException e) {
            throw new PaiementException("Stripe a refusé la création du paiement : " + e.getMessage(), e);
        }
    }

    @Override
    public EtatPaiement consulter(String referenceExterne) {
        try {
            Session s = stripe.v1().checkout().sessions().retrieve(referenceExterne,
                    SessionRetrieveParams.builder().addExpand("payment_intent").build());
            PaymentIntent pi = s.getPaymentIntentObject();
            String intentionId = pi != null ? pi.getId() : s.getPaymentIntent();
            if ("expired".equals(s.getStatus())) return new EtatPaiement(Statut.ECHOUE, intentionId, "Lien de paiement expiré");
            if (pi == null) return new EtatPaiement(Statut.EN_ATTENTE, null, null);
            return switch (pi.getStatus()) {
                case "succeeded" -> new EtatPaiement(Statut.PAYE, intentionId, null);
                case "requires_capture" -> new EtatPaiement(Statut.AUTORISE, intentionId, null);
                case "canceled" -> new EtatPaiement(Statut.ANNULE, intentionId, pi.getCancellationReason());
                default -> "complete".equals(s.getStatus()) && "unpaid".equals(s.getPaymentStatus())
                        ? new EtatPaiement(Statut.EN_ATTENTE, intentionId, "Paiement en cours de traitement")
                        : new EtatPaiement(Statut.EN_ATTENTE, intentionId, null);
            };
        } catch (StripeException e) {
            throw new PaiementException("Impossible de consulter le paiement chez Stripe : " + e.getMessage(), e);
        }
    }

    @Override
    public void capturer(String intentionId, BigDecimal montant) {
        try {
            stripe.v1().paymentIntents().capture(intentionId,
                    PaymentIntentCaptureParams.builder().setAmountToCapture(enCentimes(montant)).build());
        } catch (StripeException e) {
            throw new PaiementException("Stripe a refusé la capture de la caution : " + e.getMessage(), e);
        }
    }

    @Override
    public void liberer(String intentionId) {
        try {
            stripe.v1().paymentIntents().cancel(intentionId);
        } catch (StripeException e) {
            throw new PaiementException("Stripe a refusé la libération de la caution : " + e.getMessage(), e);
        }
    }

    @Override
    public Optional<NotificationPrestataire> lireNotification(String corps, String signature) {
        if (secretWebhook == null || secretWebhook.isBlank()) {
            throw new SecurityException("location.paiement.stripe.secret-webhook n'est pas configuré.");
        }
        Event event;
        try {
            event = stripe.constructEvent(corps, signature, secretWebhook);
        } catch (SignatureVerificationException e) {
            throw new SecurityException("Signature Stripe invalide", e);
        }
        if (!EVENEMENTS_SESSION.contains(event.getType()) && !EVENEMENTS_INTENTION.contains(event.getType())) {
            return Optional.empty();
        }
        // On ne lit que l'identifiant de l'objet : l'état réel est ensuite relu chez Stripe (consulter).
        String id;
        try {
            var donnees = event.getDataObjectDeserializer();
            StripeObject objet = donnees.getObject().isPresent() ? donnees.getObject().get() : donnees.deserializeUnsafe();
            id = objet instanceof HasId avecId ? avecId.getId() : null;
        } catch (EventDataObjectDeserializationException e) {
            throw new PaiementException("Événement Stripe illisible : " + event.getId(), e);
        }
        if (id == null) return Optional.empty();
        if (EVENEMENTS_SESSION.contains(event.getType())) return Optional.of(new NotificationPrestataire(id, null));
        if (EVENEMENTS_INTENTION.contains(event.getType())) return Optional.of(new NotificationPrestataire(null, id));
        return Optional.empty();
    }

    static long enCentimes(BigDecimal montant) {
        return montant.movePointRight(2).setScale(0, java.math.RoundingMode.HALF_UP).longValueExact();
    }
}
