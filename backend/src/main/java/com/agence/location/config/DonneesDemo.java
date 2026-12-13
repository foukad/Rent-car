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
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.Resource;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Jeu de données de démonstration, chargé uniquement avec le profil « dev » depuis
 * {@code donnees-demo.json} (modifiable sans recompiler via {@code location.demo.fichier}).
 * Les dates des réservations sont relatives à aujourd'hui pour que la démo reste à jour.
 */
@Configuration
@Profile("dev")
public class DonneesDemo {

    private static final Logger log = LoggerFactory.getLogger(DonneesDemo.class);

    // ---- Format du fichier JSON ----

    record JeuDeDonnees(List<VehiculeDemo> vehicules, List<ClientDemo> clients, List<CompteDemo> comptes,
                        List<ReservationDemo> reservations) {
    }

    record VehiculeDemo(String immatriculation, String marque, String modele, TypeVehicule type, Carburant carburant,
                        Integer places, BigDecimal volumeM3, Integer kilometrage, BigDecimal tarifJournalier,
                        BigDecimal caution, StatutVehicule statut) {
    }

    /** @param permisDepuisMois alternative à {@code datePermis} : permis obtenu il y a N mois */
    record ClientDemo(String nom, String prenom, String email, String telephone, String numeroPermis,
                      LocalDate datePermis, Integer permisDepuisMois) {
    }

    /** @param client email de la fiche client rattachée (comptes CLIENT) */
    record CompteDemo(String email, String motDePasse, Role role, String client) {
    }

    /** @param depart état des lieux de départ : la réservation est alors démarrée (kilométrage du véhicule par défaut) */
    record ReservationDemo(String client, String vehicule, Integer debutDansJours, Integer jours, String notes,
                           DepartDemo depart, Boolean preautoriserCaution, List<NouveauPaiement> paiements) {
    }

    record DepartDemo(Integer kilometrage, Integer carburant, Proprete proprete, List<DommageSaisi> dommages,
                      String observations) {
    }

    // ---- Chargement ----

    @Bean
    ApplicationRunner chargerDonneesDemo(VehiculeRepository vehicules, ClientRepository clients,
                                         ReservationService reservations, AuthService comptes,
                                         PaiementEnLigneService paiements, JsonMapper json, Clock clock,
                                         @Value("${location.demo.fichier:classpath:donnees-demo.json}") Resource fichier) {
        return args -> {
            if (vehicules.count() > 0) return;
            JeuDeDonnees jeu = lire(json, fichier);
            LocalDate aujourdhui = LocalDate.now(clock);

            Map<String, Vehicule> parImmat = new HashMap<>();
            for (VehiculeDemo d : jeu.vehicules()) {
                parImmat.put(d.immatriculation(), vehicules.save(vehicule(d)));
            }

            Map<String, Client> parEmail = new HashMap<>();
            for (ClientDemo d : jeu.clients()) {
                parEmail.put(d.email(), clients.save(client(d, aujourdhui)));
            }

            for (CompteDemo c : jeu.comptes()) {
                comptes.creerCompte(c.email(), c.motDePasse(), c.role(), c.client() == null ? null : trouver(parEmail, c.client()));
            }

            for (ReservationDemo d : jeu.reservations()) {
                Client client = trouver(parEmail, d.client());
                Vehicule vehicule = trouver(parImmat, d.vehicule());
                LocalDate debut = aujourdhui.plusDays(d.debutDansJours() == null ? 0 : d.debutDansJours());
                Reservation r = reservations.reserver(new NouvelleReservation(client.getId(), vehicule.getId(),
                        debut, debut.plusDays(d.jours() == null ? 1 : d.jours()), d.notes()));

                if (d.depart() != null) {
                    DepartDemo dep = d.depart();
                    reservations.demarrer(r.getId(), new EtatDesLieuxSaisi(
                            dep.kilometrage() != null ? dep.kilometrage() : vehicule.getKilometrage(),
                            dep.carburant() != null ? dep.carburant() : EtatDesLieux.CARBURANT_PLEIN,
                            dep.proprete(), dep.dommages(), dep.observations()), "gestionnaire@agence.fr");
                }
                if (Boolean.TRUE.equals(d.preautoriserCaution())) {
                    if ("simulation".equals(paiements.codePrestataire())) {
                        paiements.preautoriserCaution(r.getId());
                    } else {
                        // Avec un vrai prestataire, on n'ouvre pas d'empreinte au démarrage : caution notée comme encaissée.
                        reservations.enregistrerPaiement(r.getId(), new NouveauPaiement(r.getCaution(),
                                ModePaiement.CARTE, TypePaiement.CAUTION, "Empreinte CB"));
                    }
                }
                if (d.paiements() != null) {
                    d.paiements().forEach(p -> reservations.enregistrerPaiement(r.getId(), p));
                }
            }

            log.info("Données de démonstration chargées depuis {} : {} véhicules, {} clients, {} réservations.",
                    fichier.getFilename(), vehicules.count(), clients.count(), jeu.reservations().size());
            log.info("Comptes de démo : gestionnaire@agence.fr / gestion123 · marie.martin@example.com / client123");
        };
    }

    static JeuDeDonnees lire(JsonMapper json, Resource fichier) throws IOException {
        try (InputStream in = fichier.getInputStream()) {
            return json.readValue(in, JeuDeDonnees.class);
        }
    }

    private static <T> T trouver(Map<String, T> index, String cle) {
        T valeur = index.get(cle);
        if (valeur == null) throw new IllegalStateException("donnees-demo.json : référence inconnue « " + cle + " »");
        return valeur;
    }

    private static Vehicule vehicule(VehiculeDemo d) {
        Vehicule v = new Vehicule();
        v.setImmatriculation(d.immatriculation());
        v.setMarque(d.marque());
        v.setModele(d.modele());
        v.setType(d.type());
        v.setCarburant(d.carburant());
        v.setPlaces(d.places());
        v.setVolumeM3(d.volumeM3());
        v.setKilometrage(d.kilometrage());
        v.setTarifJournalier(d.tarifJournalier());
        v.setCaution(d.caution());
        if (d.statut() != null) v.setStatut(d.statut());
        return v;
    }

    private static Client client(ClientDemo d, LocalDate aujourdhui) {
        Client c = new Client();
        c.setNom(d.nom());
        c.setPrenom(d.prenom());
        c.setEmail(d.email());
        c.setTelephone(d.telephone());
        c.setNumeroPermis(d.numeroPermis());
        c.setDatePermis(d.datePermis() != null ? d.datePermis() : aujourdhui.minusMonths(d.permisDepuisMois()));
        return c;
    }
}
