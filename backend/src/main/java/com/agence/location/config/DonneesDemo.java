package com.agence.location.config;

import com.agence.location.domain.*;
import com.agence.location.repository.ClientRepository;
import com.agence.location.repository.VehiculeRepository;
import com.agence.location.securite.AuthService;
import com.agence.location.service.DommageSaisi;
import com.agence.location.service.EtatDesLieuxSaisi;
import com.agence.location.service.NouveauPaiement;
import com.agence.location.service.NouvelleReservation;
import com.agence.location.service.ReservationService;
import com.agence.location.service.paiement.PaiementEnLigneService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Jeu de données de démonstration, chargé uniquement avec le profil « dev ». */
@Configuration
@Profile("dev")
public class DonneesDemo {

    private static final Logger log = LoggerFactory.getLogger(DonneesDemo.class);

    @Bean
    ApplicationRunner chargerDonneesDemo(VehiculeRepository vehicules, ClientRepository clients,
                                         ReservationService reservations, AuthService comptes,
                                         PaiementEnLigneService paiements) {
        return args -> {
            if (vehicules.count() > 0) return;

            Vehicule clio = vehicules.save(vehicule("AB-123-CD", "Renault", "Clio V", TypeVehicule.VOITURE, Carburant.ESSENCE, 5, null, 23_450, "39.00", "800"));
            Vehicule c208 = vehicules.save(vehicule("EF-456-GH", "Peugeot", "208", TypeVehicule.VOITURE, Carburant.DIESEL, 5, null, 41_200, "42.00", "800"));
            vehicules.save(vehicule("IJ-789-KL", "Tesla", "Model 3", TypeVehicule.VOITURE, Carburant.ELECTRIQUE, 5, null, 12_800, "89.00", "1500"));
            vehicules.save(vehicule("MN-012-OP", "Toyota", "Yaris Hybride", TypeVehicule.VOITURE, Carburant.HYBRIDE, 5, null, 8_300, "45.00", "800"));
            Vehicule kangoo = vehicules.save(vehicule("QR-345-ST", "Renault", "Kangoo Van", TypeVehicule.UTILITAIRE, Carburant.DIESEL, 2, "3.3", 56_900, "49.00", "1000"));
            vehicules.save(vehicule("UV-678-WX", "Renault", "Master L2H2", TypeVehicule.UTILITAIRE, Carburant.DIESEL, 3, "10.8", 88_150, "79.00", "1200"));
            Vehicule ducato = vehicule("YZ-901-AB", "Fiat", "Ducato 12 m³", TypeVehicule.UTILITAIRE, Carburant.DIESEL, 3, "12.0", 102_400, "85.00", "1200");
            ducato.setStatut(StatutVehicule.MAINTENANCE);
            vehicules.save(ducato);

            Client marie = clients.save(client("Martin", "Marie", "marie.martin@example.com", "06 12 34 56 78", "12AB34567", LocalDate.of(2012, 6, 15)));
            Client karim = clients.save(client("Benali", "Karim", "karim.benali@example.com", "06 98 76 54 32", "15CD89012", LocalDate.of(2016, 3, 2)));
            clients.save(client("Dubois", "Léa", "lea.dubois@example.com", "07 11 22 33 44", "24EF34567", LocalDate.now().minusMonths(6)));

            // Comptes de démonstration (applications mobiles et back-office)
            comptes.creerCompte("gestionnaire@agence.fr", "gestion123", Role.GESTIONNAIRE, null);
            comptes.creerCompte(marie.getEmail(), "client123", Role.CLIENT, marie);
            comptes.creerCompte(karim.getEmail(), "client123", Role.CLIENT, karim);

            LocalDate j = LocalDate.now();
            Reservation enCours = reservations.reserver(new NouvelleReservation(marie.getId(), clio.getId(), j, j.plusDays(3), "Location week-end"));
            reservations.demarrer(enCours.getId(), new EtatDesLieuxSaisi(clio.getKilometrage(), 8, Proprete.PROPRE,
                    List.of(new DommageSaisi("Pare-chocs arrière", "Rayure de 5 cm", GraviteDommage.LEGER, false)),
                    "Véhicule propre, plein fait."), "gestionnaire@agence.fr");
            if ("simulation".equals(paiements.codePrestataire())) {
                paiements.preautoriserCaution(enCours.getId());
            } else {
                reservations.enregistrerPaiement(enCours.getId(), new NouveauPaiement(new BigDecimal("800"), ModePaiement.CARTE, TypePaiement.CAUTION, "Empreinte CB"));
            }
            reservations.enregistrerPaiement(enCours.getId(), new NouveauPaiement(new BigDecimal("50"), ModePaiement.CARTE, TypePaiement.ACOMPTE, null));

            reservations.reserver(new NouvelleReservation(karim.getId(), kangoo.getId(), j.plusDays(2), j.plusDays(4), "Déménagement"));
            reservations.reserver(new NouvelleReservation(karim.getId(), c208.getId(), j.plusDays(10), j.plusDays(17), null));

            log.info("Données de démonstration chargées : {} véhicules, {} clients.", vehicules.count(), clients.count());
            log.info("Comptes de démo : gestionnaire@agence.fr / gestion123 · marie.martin@example.com / client123");
        };
    }

    private static Vehicule vehicule(String immat, String marque, String modele, TypeVehicule type, Carburant carburant,
                                     int places, String volume, int km, String tarif, String caution) {
        Vehicule v = new Vehicule();
        v.setImmatriculation(immat);
        v.setMarque(marque);
        v.setModele(modele);
        v.setType(type);
        v.setCarburant(carburant);
        v.setPlaces(places);
        v.setVolumeM3(volume == null ? null : new BigDecimal(volume));
        v.setKilometrage(km);
        v.setTarifJournalier(new BigDecimal(tarif));
        v.setCaution(new BigDecimal(caution));
        return v;
    }

    private static Client client(String nom, String prenom, String email, String tel, String permis, LocalDate datePermis) {
        Client c = new Client();
        c.setNom(nom);
        c.setPrenom(prenom);
        c.setEmail(email);
        c.setTelephone(tel);
        c.setNumeroPermis(permis);
        c.setDatePermis(datePermis);
        return c;
    }
}
