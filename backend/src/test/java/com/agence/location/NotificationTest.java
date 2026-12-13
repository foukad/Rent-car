package com.agence.location;

import com.agence.location.domain.Client;
import com.agence.location.domain.Notification;
import com.agence.location.domain.Reservation;
import com.agence.location.domain.TypeVehicule;
import com.agence.location.domain.Vehicule;
import com.agence.location.service.ClientService;
import com.agence.location.service.NouvelleReservation;
import com.agence.location.service.ReservationService;
import com.agence.location.service.VehiculeService;
import com.agence.location.service.notification.NotificationService;
import com.agence.location.service.notification.RappelsDepart;
import com.agence.location.service.paiement.PaiementEnLigneService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import static com.agence.location.HorlogeDeTest.AUJOURDHUI;
import static org.assertj.core.api.Assertions.assertThat;

/** Sans @Transactional : les notifications partent après validation de la transaction métier. */
@SpringBootTest
@ActiveProfiles("test")
@Import(HorlogeDeTest.class)
class NotificationTest {

    @Autowired ReservationService reservations;
    @Autowired PaiementEnLigneService paiements;
    @Autowired NotificationService notifications;
    @Autowired RappelsDepart rappels;
    @Autowired VehiculeService vehicules;
    @Autowired ClientService clients;

    @Test
    void reservationPaiementCautionEtAnnulationNotifientLeClientEtLAgence() {
        Vehicule v = vehicules.creer(Fixtures.vehicule(TypeVehicule.VOITURE, "45.00"));
        Client c = clients.creer(Fixtures.client(AUJOURDHUI.minusYears(4)));
        Reservation r = reservations.reserver(new NouvelleReservation(c.getId(), v.getId(), AUJOURDHUI.plusDays(1), AUJOURDHUI.plusDays(3), null));

        assertThat(rappels.envoyerRappels()).isGreaterThanOrEqualTo(1);
        assertThat(rappels.envoyerRappels()).isZero(); // pas de doublon

        paiements.payer(r.getId(), null);
        paiements.preautoriserCaution(r.getId());
        reservations.annuler(r.getId()); // libère automatiquement l'empreinte

        assertThat(notifications.duClient(c.getId())).extracting(Notification::getTitre)
                .anyMatch(t -> t.startsWith("Réservation confirmée"))
                .anyMatch(t -> t.startsWith("Votre location commence demain"))
                .anyMatch(t -> t.startsWith("Paiement reçu"))
                .anyMatch(t -> t.startsWith("Caution pré-autorisée"))
                .anyMatch(t -> t.startsWith("Réservation annulée"))
                .anyMatch(t -> t.startsWith("Caution libérée"));
        assertThat(notifications.nonLuesClient(c.getId())).isEqualTo(6);
        assertThat(notifications.deLAgence()).extracting(Notification::getTitre)
                .contains("Nouvelle réservation " + r.getReference());

        notifications.toutMarquerLu(c.getId());
        assertThat(notifications.nonLuesClient(c.getId())).isZero();
    }
}
