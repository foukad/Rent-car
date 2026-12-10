package com.agence.location.service.paiement;

import com.agence.location.domain.*;
import com.agence.location.repository.ReservationRepository;
import com.agence.location.repository.TransactionEnLigneRepository;
import com.agence.location.service.EvenementReservation;
import com.agence.location.service.RegleMetierException;
import com.agence.location.service.RessourceIntrouvableException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionalEventListener;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;

import static com.agence.location.service.EvenementReservation.Type.*;

/**
 * Paiement en ligne de la location et pré-autorisation (empreinte bancaire) de la caution.
 * Le prestataire est abstrait par {@link PrestatairePaiement}.
 */
@Service
@Transactional
public class PaiementEnLigneService {

    private static final Logger log = LoggerFactory.getLogger(PaiementEnLigneService.class);

    private final PrestatairePaiement prestataire;
    private final TransactionEnLigneRepository transactions;
    private final ReservationRepository reservations;
    private final PaiementProperties props;
    private final ApplicationEventPublisher evenements;
    private final Clock clock;

    public PaiementEnLigneService(PrestatairePaiement prestataire, TransactionEnLigneRepository transactions,
                                  ReservationRepository reservations, PaiementProperties props,
                                  ApplicationEventPublisher evenements, Clock clock) {
        this.prestataire = prestataire;
        this.transactions = transactions;
        this.reservations = reservations;
        this.props = props;
        this.evenements = evenements;
        this.clock = clock;
    }

    /**
     * Ouvre un paiement en ligne du reste à payer (ou d'un acompte si {@code montant} est inférieur).
     * Un lien encore en attente pour le même montant est réutilisé plutôt que d'en créer un second.
     */
    public TransactionEnLigne payer(Long reservationId, BigDecimal montant) {
        Reservation r = reservation(reservationId);
        if (r.getStatut() == StatutReservation.ANNULEE) {
            throw new RegleMetierException("Impossible de payer une réservation annulée.");
        }
        BigDecimal reste = r.getResteAPayer();
        if (reste.signum() <= 0) throw new RegleMetierException("Il n'y a plus rien à payer sur cette réservation.");
        BigDecimal aPayer = montant == null ? reste : montant;
        if (aPayer.signum() <= 0) throw new RegleMetierException("Le montant doit être positif.");
        if (aPayer.compareTo(reste) > 0) {
            throw new RegleMetierException("Le montant dépasse le reste à payer (" + reste + " €).");
        }
        Optional<TransactionEnLigne> enCours = r.getTransactions().stream()
                .filter(t -> t.getNature() == NatureTransaction.PAIEMENT && t.getStatut() == StatutTransaction.EN_ATTENTE)
                .filter(t -> t.getMontant().compareTo(aPayer) == 0 && t.getUrlPaiement() != null)
                .findFirst();
        if (enCours.isPresent()) return enCours.get();
        return ouvrir(r, NatureTransaction.PAIEMENT, aPayer, "Location " + r.getReference() + " · " + r.getVehicule().getLibelle());
    }

    /**
     * Bloque le montant de la caution sur la carte du client, sans le débiter. Possible à partir de
     * {@code preautorisationJoursAvant} jours avant le départ, car une empreinte expire au bout de 7 jours.
     */
    public TransactionEnLigne preautoriserCaution(Long reservationId) {
        Reservation r = reservation(reservationId);
        if (r.getStatut() != StatutReservation.RESERVEE && r.getStatut() != StatutReservation.EN_COURS) {
            throw new RegleMetierException("La caution se pré-autorise avant ou pendant la location.");
        }
        LocalDate auPlusTot = r.getDateDebut().minusDays(props.preautorisationJoursAvant());
        if (LocalDate.now(clock).isBefore(auPlusTot)) {
            throw new RegleMetierException("La caution pourra être pré-autorisée à partir du " + auPlusTot
                    + " (une empreinte bancaire n'est valable que quelques jours).");
        }
        Optional<TransactionEnLigne> existante = r.getCautionEnLigne()
                .filter(t -> t.getStatut() == StatutTransaction.AUTORISEE || t.getStatut() == StatutTransaction.EN_ATTENTE);
        if (existante.isPresent()) {
            if (existante.get().getStatut() == StatutTransaction.AUTORISEE) {
                throw new RegleMetierException("La caution est déjà pré-autorisée.");
            }
            return existante.get();
        }
        return ouvrir(r, NatureTransaction.CAUTION, r.getCaution(),
                "Caution " + r.getReference() + " · " + r.getVehicule().getLibelle() + " (empreinte, non débitée)");
    }

    /** Relit l'état chez le prestataire (au retour de la page de paiement, sans attendre le webhook). */
    public TransactionEnLigne actualiser(Long transactionId) {
        TransactionEnLigne t = transactions.findByIdPourMiseAJour(transactionId)
                .orElseThrow(() -> new RessourceIntrouvableException("Transaction", transactionId));
        if (t.getStatut() == StatutTransaction.EN_ATTENTE || t.getStatut() == StatutTransaction.AUTORISEE) {
            appliquer(t, prestataire.consulter(t.getReferenceExterne()));
        }
        return t;
    }

    /** Notification serveur à serveur du prestataire (signature vérifiée par le prestataire). */
    public void traiterNotification(String corps, String signature) {
        prestataire.lireNotification(corps, signature).ifPresent(n -> {
            Optional<TransactionEnLigne> t = n.referenceExterne() != null
                    ? transactions.findByReferenceExterne(n.referenceExterne())
                    : transactions.findFirstByIntentionId(n.intentionId());
            t.ifPresentOrElse(tr -> actualiser(tr.getId()),
                    () -> log.info("Notification de paiement ignorée (transaction inconnue) : {}", n));
        });
    }

    /**
     * Au retour : débite {@code retenue} sur l'empreinte (le reste est libéré par la banque),
     * ou libère toute l'empreinte si la retenue vaut 0.
     */
    public TransactionEnLigne regulariserCaution(Long reservationId, BigDecimal retenue) {
        Reservation r = reservation(reservationId);
        TransactionEnLigne t = r.getCautionEnLigne()
                .filter(c -> c.getStatut() == StatutTransaction.AUTORISEE)
                .orElseThrow(() -> new RegleMetierException("Aucune caution pré-autorisée à régulariser."));
        t = transactions.findByIdPourMiseAJour(t.getId()).orElseThrow();
        BigDecimal montant = retenue == null ? BigDecimal.ZERO : retenue;
        if (montant.signum() < 0) throw new RegleMetierException("La retenue ne peut pas être négative.");
        if (montant.signum() > 0) {
            if (r.getStatut() != StatutReservation.TERMINEE) {
                throw new RegleMetierException("Une retenue sur caution ne se fait qu'après le retour du véhicule.");
            }
            if (montant.compareTo(t.getMontant()) > 0) {
                throw new RegleMetierException("La retenue dépasse le montant pré-autorisé (" + t.getMontant() + " €).");
            }
            if (montant.compareTo(r.getResteAPayer()) > 0) {
                throw new RegleMetierException("La retenue dépasse le reste à payer (" + r.getResteAPayer() + " €).");
            }
            prestataire.capturer(t.getIntentionId(), montant);
            t.setStatut(StatutTransaction.CAPTUREE);
            t.setMontantCapture(montant);
            r.ajouterPaiement(paiement(montant, TypePaiement.RETENUE_CAUTION,
                    "Retenue sur l'empreinte bancaire (" + prestataire.code() + " " + t.getIntentionId() + ")"));
            maj(t, null);
            evenements.publishEvent(new EvenementReservation(r.getId(), CAUTION_RETENUE, montant));
        } else {
            prestataire.liberer(t.getIntentionId());
            t.setStatut(StatutTransaction.LIBEREE);
            t.setMontantCapture(BigDecimal.ZERO);
            maj(t, null);
            evenements.publishEvent(new EvenementReservation(r.getId(), CAUTION_LIBEREE, t.getMontant()));
        }
        return t;
    }

    /** Une réservation annulée libère automatiquement l'empreinte de caution éventuelle. */
    @TransactionalEventListener
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void surEvenement(EvenementReservation e) {
        if (e.type() != ANNULEE) return;
        Reservation r = reservation(e.reservationId());
        if (r.getCautionPreautorisee().signum() > 0) {
            try {
                regulariserCaution(r.getId(), BigDecimal.ZERO);
            } catch (RuntimeException ex) {
                log.error("Libération automatique de la caution impossible pour {}", r.getReference(), ex);
            }
        }
    }

    public String codePrestataire() {
        return prestataire.code();
    }

    // ---------------------------------------------------------------------------------------------

    private TransactionEnLigne ouvrir(Reservation r, NatureTransaction nature, BigDecimal montant, String libelle) {
        TransactionEnLigne t = new TransactionEnLigne();
        t.setReservation(r);
        t.setNature(nature);
        t.setPrestataire(prestataire.code());
        t.setMontant(montant);
        t.setCreeLe(LocalDateTime.now(clock));
        t.setMajLe(t.getCreeLe());
        t = transactions.saveAndFlush(t);
        r.getTransactions().add(t);

        PrestatairePaiement.SessionPaiement session = prestataire.creerSession(new PrestatairePaiement.DemandePaiement(
                t.getId(), r.getReference(), libelle, montant, props.devise(),
                nature == NatureTransaction.CAUTION, r.getClient().getEmail(), props.urlRetour().toString()));
        t.setReferenceExterne(session.referenceExterne());
        t.setUrlPaiement(session.url());
        if (session.etatImmediat() != null) appliquer(t, session.etatImmediat());
        return t;
    }

    private void appliquer(TransactionEnLigne t, PrestatairePaiement.EtatPaiement etat) {
        if (etat.intentionId() != null) t.setIntentionId(etat.intentionId());
        Reservation r = t.getReservation();
        StatutTransaction avant = t.getStatut();
        switch (etat.statut()) {
            case PAYE -> {
                if (t.getNature() == NatureTransaction.PAIEMENT && avant == StatutTransaction.EN_ATTENTE) {
                    t.setStatut(StatutTransaction.PAYEE);
                    TypePaiement type = t.getMontant().compareTo(r.getResteAPayer()) >= 0 ? TypePaiement.SOLDE : TypePaiement.ACOMPTE;
                    r.ajouterPaiement(paiement(t.getMontant(), type,
                            "Paiement en ligne (" + t.getPrestataire() + " " + t.getIntentionId() + ")"));
                    evenements.publishEvent(new EvenementReservation(r.getId(), PAIEMENT_RECU, t.getMontant()));
                }
            }
            case AUTORISE -> {
                if (t.getNature() == NatureTransaction.CAUTION && avant == StatutTransaction.EN_ATTENTE) {
                    t.setStatut(StatutTransaction.AUTORISEE);
                    evenements.publishEvent(new EvenementReservation(r.getId(), CAUTION_AUTORISEE, t.getMontant()));
                }
            }
            case ANNULE -> {
                if (avant == StatutTransaction.AUTORISEE) {
                    // Annulée sans action de l'agence : l'empreinte a expiré chez la banque.
                    t.setStatut(StatutTransaction.EXPIREE);
                    evenements.publishEvent(new EvenementReservation(r.getId(), CAUTION_EXPIREE, t.getMontant()));
                } else if (avant == StatutTransaction.EN_ATTENTE) {
                    t.setStatut(StatutTransaction.ECHOUEE);
                }
            }
            case ECHOUE -> {
                if (avant == StatutTransaction.EN_ATTENTE) {
                    t.setStatut(StatutTransaction.ECHOUEE);
                    evenements.publishEvent(new EvenementReservation(r.getId(), PAIEMENT_ECHOUE, t.getMontant()));
                }
            }
            case EN_ATTENTE -> { }
        }
        maj(t, etat.message());
    }

    private Paiement paiement(BigDecimal montant, TypePaiement type, String commentaire) {
        Paiement p = new Paiement();
        p.setMontant(montant);
        p.setMode(ModePaiement.CARTE);
        p.setType(type);
        p.setCommentaire(commentaire.length() > 255 ? commentaire.substring(0, 255) : commentaire);
        p.setDate(LocalDateTime.now(clock));
        return p;
    }

    private void maj(TransactionEnLigne t, String message) {
        if (message != null) t.setMessage(message.length() > 255 ? message.substring(0, 255) : message);
        t.setMajLe(LocalDateTime.now(clock));
    }

    private Reservation reservation(Long id) {
        return reservations.findById(id).orElseThrow(() -> new RessourceIntrouvableException("Réservation", id));
    }
}
