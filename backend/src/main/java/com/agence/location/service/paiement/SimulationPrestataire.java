package com.agence.location.service.paiement;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Prestataire factice pour le développement et les démos : tout paiement est accepté immédiatement,
 * sans saisie de carte. Actif par défaut, tant que {@code location.paiement.prestataire} ne vaut pas « stripe ».
 */
@Component
@ConditionalOnProperty(prefix = "location.paiement", name = "prestataire", havingValue = "simulation", matchIfMissing = true)
public class SimulationPrestataire implements PrestatairePaiement {

    private static final Logger log = LoggerFactory.getLogger(SimulationPrestataire.class);

    private final Map<String, EtatPaiement> sessions = new ConcurrentHashMap<>();

    @Override
    public String code() {
        return "simulation";
    }

    @Override
    public SessionPaiement creerSession(DemandePaiement d) {
        String ref = "sim_cs_" + UUID.randomUUID();
        EtatPaiement etat = new EtatPaiement(d.captureDifferee() ? Statut.AUTORISE : Statut.PAYE,
                "sim_pi_" + UUID.randomUUID(), "Paiement simulé");
        sessions.put(ref, etat);
        log.info("Paiement simulé {} : {} {} ({})", ref, d.montant(), d.devise(), d.libelle());
        return new SessionPaiement(ref, null, etat);
    }

    @Override
    public EtatPaiement consulter(String referenceExterne) {
        return sessions.getOrDefault(referenceExterne, new EtatPaiement(Statut.ECHOUE, null, "Session inconnue"));
    }

    @Override
    public void capturer(String intentionId, BigDecimal montant) {
        log.info("Capture simulée de {} sur {}", montant, intentionId);
    }

    @Override
    public void liberer(String intentionId) {
        log.info("Libération simulée de {}", intentionId);
    }

    @Override
    public Optional<NotificationPrestataire> lireNotification(String corps, String signature) {
        return Optional.empty();
    }
}
