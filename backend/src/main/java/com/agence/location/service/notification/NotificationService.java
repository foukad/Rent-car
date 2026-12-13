package com.agence.location.service.notification;

import com.agence.location.domain.Notification;
import com.agence.location.domain.Reservation;
import com.agence.location.repository.NotificationRepository;
import com.agence.location.repository.ReservationRepository;
import com.agence.location.service.EvenementReservation;
import com.agence.location.service.RessourceIntrouvableException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionalEventListener;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/**
 * Notifications de réservation : enregistrées pour les applications (in-app) et diffusées
 * sur les canaux configurés (email). Déclenchées après validation de la transaction métier.
 */
@Service
@Transactional
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);
    private static final DateTimeFormatter JOUR = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.FRANCE);
    private static final int LIMITE_LISTE = 50;

    private final NotificationRepository notifications;
    private final ReservationRepository reservations;
    private final List<CanalNotification> canaux;
    private final NotificationProperties props;
    private final Clock clock;

    public NotificationService(NotificationRepository notifications, ReservationRepository reservations,
                               List<CanalNotification> canaux, NotificationProperties props, Clock clock) {
        this.notifications = notifications;
        this.reservations = reservations;
        this.canaux = canaux;
        this.props = props;
        this.clock = clock;
    }

    @TransactionalEventListener(fallbackExecution = true)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void surEvenement(EvenementReservation e) {
        try {
            Reservation r = reservations.findById(e.reservationId()).orElse(null);
            if (r == null) return;
            String ref = r.getReference();
            String vehicule = r.getVehicule().getLibelle();
            String client = r.getClient().getNomComplet();
            String periode = "du " + JOUR.format(r.getDateDebut()) + " au " + JOUR.format(r.getDateFin());
            switch (e.type()) {
                case CREEE -> {
                    pourClient(r, "Réservation confirmée " + ref,
                            "Votre réservation de la " + vehicule + " " + periode + " est confirmée. Montant prévu : "
                                    + euros(r.getMontantPrevu()) + ", caution : " + euros(r.getCaution()) + ".");
                    pourAgence(r, "Nouvelle réservation " + ref, client + " a réservé la " + vehicule + " " + periode + ".");
                }
                case ANNULEE -> {
                    pourClient(r, "Réservation annulée " + ref, "Votre réservation de la " + vehicule + " " + periode + " est annulée.");
                    pourAgence(r, "Réservation annulée " + ref, "La réservation de " + client + " (" + vehicule + ") est annulée.");
                }
                case RAPPEL_DEPART -> pourClient(r, "Votre location commence demain",
                        "Rendez-vous à l'agence le " + JOUR.format(r.getDateDebut()) + " pour la " + vehicule
                                + ". Pensez à votre permis de conduire et à une carte bancaire pour la caution ("
                                + euros(r.getCaution()) + ").");
                case DEMARREE -> pourClient(r, "Bonne route ! " + ref,
                        "Votre location de la " + vehicule + " a commencé. Retour prévu le " + JOUR.format(r.getDateFin())
                                + ". L'état des lieux de départ est consultable dans l'application.");
                case CLOTUREE -> pourClient(r, "Location terminée " + ref,
                        "Merci ! Total de la location : " + euros(r.getMontantTotal()) + ", reste à payer : "
                                + euros(r.getResteAPayer()) + ". L'état des lieux de retour est consultable dans l'application.");
                case PAIEMENT_RECU -> {
                    pourClient(r, "Paiement reçu " + ref, "Nous avons bien reçu votre paiement de " + euros(e.montant()) + ".");
                    pourAgence(r, "Paiement reçu " + ref, client + " a payé " + euros(e.montant()) + ".");
                }
                case PAIEMENT_ECHOUE -> pourClient(r, "Paiement non abouti " + ref,
                        "Le paiement de " + euros(e.montant()) + " n'a pas abouti. Vous pouvez réessayer depuis l'application.");
                case CAUTION_AUTORISEE -> {
                    pourClient(r, "Caution pré-autorisée " + ref, "Un montant de " + euros(e.montant())
                            + " est bloqué sur votre carte pour la caution. Il n'est pas débité et sera libéré après le retour du véhicule.");
                    pourAgence(r, "Caution pré-autorisée " + ref, "Empreinte de " + euros(e.montant()) + " pour " + client + ".");
                }
                case CAUTION_LIBEREE -> pourClient(r, "Caution libérée " + ref,
                        "L'empreinte de " + euros(e.montant()) + " sur votre carte est levée. Aucun montant n'a été débité.");
                case CAUTION_RETENUE -> pourClient(r, "Retenue sur caution " + ref,
                        euros(e.montant()) + " ont été débités sur la caution pour couvrir les frais constatés au retour"
                                + " (détail dans l'application). Le reste de l'empreinte est libéré.");
                case CAUTION_EXPIREE -> pourAgence(r, "Caution expirée " + ref,
                        "L'empreinte bancaire de " + client + " (" + euros(e.montant()) + ") a expiré avant la régularisation."
                                + " Demandez une nouvelle pré-autorisation si le véhicule n'est pas encore rendu.");
            }
        } catch (RuntimeException ex) {
            // Une notification ratée ne doit jamais faire échouer l'opération métier.
            log.error("Notification impossible pour {}", e, ex);
        }
    }

    @Transactional(readOnly = true)
    public List<Notification> duClient(Long clientId) {
        return notifications.findByClientIdOrderByCreeLeDescIdDesc(clientId, Limit.of(LIMITE_LISTE));
    }

    @Transactional(readOnly = true)
    public List<Notification> deLAgence() {
        return notifications.findByClientIsNullOrderByCreeLeDescIdDesc(Limit.of(LIMITE_LISTE));
    }

    @Transactional(readOnly = true)
    public long nonLuesClient(Long clientId) {
        return notifications.countByClientIdAndLueFalse(clientId);
    }

    @Transactional(readOnly = true)
    public long nonLuesAgence() {
        return notifications.countByClientIsNullAndLueFalse();
    }

    /** @param clientId le client connecté, ou {@code null} pour une notification de l'agence */
    public void marquerLue(Long notificationId, Long clientId) {
        Notification n = notifications.findById(notificationId)
                .filter(x -> clientId == null ? x.getClient() == null
                        : x.getClient() != null && x.getClient().getId().equals(clientId))
                .orElseThrow(() -> new RessourceIntrouvableException("Notification", notificationId));
        n.setLue(true);
    }

    public void toutMarquerLu(Long clientId) {
        if (clientId == null) notifications.marquerToutesLuesAgence();
        else notifications.marquerToutesLuesClient(clientId);
    }

    private void pourClient(Reservation r, String titre, String message) {
        enregistrer(r, true, titre, message);
        canaux.forEach(c -> c.envoyer(r.getClient().getEmail(), false, titre, message));
    }

    private void pourAgence(Reservation r, String titre, String message) {
        enregistrer(r, false, titre, message);
        canaux.forEach(c -> c.envoyer(props.emailAgence(), true, titre, message));
    }

    private void enregistrer(Reservation r, boolean client, String titre, String message) {
        Notification n = new Notification();
        n.setClient(client ? r.getClient() : null);
        n.setTitre(titre);
        n.setMessage(message);
        n.setReservationId(r.getId());
        n.setCreeLe(LocalDateTime.now(clock));
        notifications.save(n);
    }

    private static String euros(BigDecimal montant) {
        return NumberFormat.getCurrencyInstance(Locale.FRANCE).format(montant == null ? BigDecimal.ZERO : montant);
    }
}
