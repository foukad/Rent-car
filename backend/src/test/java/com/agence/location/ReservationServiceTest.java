package com.agence.location;

import com.agence.location.domain.*;
import com.agence.location.service.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;

import static com.agence.location.HorlogeDeTest.AUJOURDHUI;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@Import(HorlogeDeTest.class)
@Transactional
class ReservationServiceTest {

    @Autowired ReservationService reservations;
    @Autowired VehiculeService vehicules;
    @Autowired ClientService clients;

    Vehicule clio;
    Client client;

    @BeforeEach
    void setUp() {
        clio = vehicules.creer(Fixtures.vehicule(TypeVehicule.VOITURE, "40.00"));
        client = clients.creer(Fixtures.client(AUJOURDHUI.minusYears(5)));
    }

    private Reservation reserver(Vehicule v, LocalDate debut, LocalDate fin) {
        return reservations.reserver(new NouvelleReservation(client.getId(), v.getId(), debut, fin, null));
    }

    @Test
    void creeUneReservationAvecReferenceEtMontant() {
        Reservation r = reserver(clio, AUJOURDHUI, AUJOURDHUI.plusDays(3));

        assertThat(r.getReference()).isEqualTo("LOC-2027-%05d".formatted(r.getId()));
        assertThat(r.getStatut()).isEqualTo(StatutReservation.RESERVEE);
        assertThat(r.getMontantPrevu()).isEqualByComparingTo("120.00");
        assertThat(r.getCaution()).isEqualByComparingTo("800");
    }

    @Test
    void refuseUnChevauchementDePeriode() {
        reserver(clio, AUJOURDHUI.plusDays(2), AUJOURDHUI.plusDays(5));

        assertThatThrownBy(() -> reserver(clio, AUJOURDHUI.plusDays(4), AUJOURDHUI.plusDays(8)))
                .isInstanceOf(RegleMetierException.class)
                .hasMessageContaining("déjà réservé");
        assertThat(vehicules.disponibles(AUJOURDHUI.plusDays(4), AUJOURDHUI.plusDays(8), null))
                .extracting(Vehicule::getId).doesNotContain(clio.getId());
        // Après la période, le véhicule est de nouveau libre
        assertThat(reserver(clio, AUJOURDHUI.plusDays(6), AUJOURDHUI.plusDays(8))).isNotNull();
    }

    @Test
    void uneAnnulationLibereLeVehicule() {
        Reservation r = reserver(clio, AUJOURDHUI, AUJOURDHUI.plusDays(2));
        reservations.annuler(r.getId());

        assertThat(reserver(clio, AUJOURDHUI, AUJOURDHUI.plusDays(2)).getStatut()).isEqualTo(StatutReservation.RESERVEE);
    }

    @Test
    void refuseLesDatesInvalides() {
        assertThatThrownBy(() -> reserver(clio, AUJOURDHUI.plusDays(3), AUJOURDHUI.plusDays(1)))
                .isInstanceOf(RegleMetierException.class);
        assertThatThrownBy(() -> reserver(clio, AUJOURDHUI.minusDays(1), AUJOURDHUI.plusDays(1)))
                .isInstanceOf(RegleMetierException.class)
                .hasMessageContaining("passé");
    }

    @Test
    void exigeDeuxAnsDePermisPourUnUtilitaire() {
        Vehicule master = vehicules.creer(Fixtures.vehicule(TypeVehicule.UTILITAIRE, "80.00"));
        Client jeune = clients.creer(Fixtures.client(AUJOURDHUI.minusMonths(18)));

        assertThatThrownBy(() -> reservations.reserver(
                new NouvelleReservation(jeune.getId(), master.getId(), AUJOURDHUI, AUJOURDHUI.plusDays(1), null)))
                .isInstanceOf(RegleMetierException.class)
                .hasMessageContaining("2 an(s) de permis");
    }

    @Test
    void refuseUnVehiculeEnMaintenance() {
        clio.setStatut(StatutVehicule.MAINTENANCE);

        assertThatThrownBy(() -> reserver(clio, AUJOURDHUI, AUJOURDHUI.plusDays(1)))
                .isInstanceOf(RegleMetierException.class)
                .hasMessageContaining("maintenance");
    }

    @Test
    void cycleCompletDepartRetourAvecFrais() {
        Reservation r = reserver(clio, AUJOURDHUI, AUJOURDHUI.plusDays(3));

        reservations.demarrer(r.getId());
        assertThat(r.getStatut()).isEqualTo(StatutReservation.EN_COURS);
        assertThat(r.getKmDepart()).isEqualTo(10_000);
        assertThat(clio.getStatut()).isEqualTo(StatutVehicule.LOUE);

        // Retour avec 1 jour de retard, 1 000 km parcourus, 150 € de dégâts
        reservations.cloturer(r.getId(), new RetourVehicule(11_000, AUJOURDHUI.plusDays(4),
                new BigDecimal("150"), "Rayure pare-choc", false));

        assertThat(r.getStatut()).isEqualTo(StatutReservation.TERMINEE);
        assertThat(r.getFraisRetard()).isEqualByComparingTo("60.00");       // 40 x 1,5
        assertThat(r.getFraisKilometrage()).isEqualByComparingTo("50.00");  // (1000 - 4 x 200) x 0,25
        assertThat(r.getMontantTotal()).isEqualByComparingTo("380.00");     // 120 + 60 + 50 + 150
        assertThat(clio.getKilometrage()).isEqualTo(11_000);
        assertThat(clio.getStatut()).isEqualTo(StatutVehicule.DISPONIBLE);
    }

    @Test
    void refuseUnKilometrageDeRetourInferieur() {
        Reservation r = reserver(clio, AUJOURDHUI, AUJOURDHUI.plusDays(1));
        reservations.demarrer(r.getId());

        assertThatThrownBy(() -> reservations.cloturer(r.getId(), new RetourVehicule(9_000, null, null, null, false)))
                .isInstanceOf(RegleMetierException.class);
    }

    @Test
    void paiementsEtCaution() {
        Reservation r = reserver(clio, AUJOURDHUI, AUJOURDHUI.plusDays(3)); // 120 €

        reservations.enregistrerPaiement(r.getId(), new NouveauPaiement(new BigDecimal("800"), ModePaiement.CARTE, TypePaiement.CAUTION, null));
        reservations.enregistrerPaiement(r.getId(), new NouveauPaiement(new BigDecimal("50"), ModePaiement.ESPECES, TypePaiement.ACOMPTE, null));

        assertThat(r.getResteAPayer()).isEqualByComparingTo("70");
        assertThat(r.getCautionDetenue()).isEqualByComparingTo("800");
        assertThatThrownBy(() -> reservations.enregistrerPaiement(r.getId(),
                new NouveauPaiement(new BigDecimal("100"), ModePaiement.CARTE, TypePaiement.SOLDE, null)))
                .hasMessageContaining("reste à payer");
        assertThatThrownBy(() -> reservations.enregistrerPaiement(r.getId(),
                new NouveauPaiement(new BigDecimal("900"), ModePaiement.CARTE, TypePaiement.RESTITUTION_CAUTION, null)))
                .hasMessageContaining("caution détenue");
    }

    @Test
    void unVehiculeLoueNePeutPasEtreRetire() {
        Reservation r = reserver(clio, AUJOURDHUI, AUJOURDHUI.plusDays(1));
        reservations.demarrer(r.getId());

        assertThatThrownBy(() -> vehicules.supprimer(clio.getId())).isInstanceOf(RegleMetierException.class);
    }
}
