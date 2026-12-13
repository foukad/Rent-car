package com.agence.location.service;

import com.agence.location.domain.*;
import com.agence.location.repository.ClientRepository;
import com.agence.location.repository.ReservationRepository;
import com.agence.location.repository.VehiculeRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class ReservationService {

    private static final EnumSet<StatutReservation> STATUTS_ACTIFS =
            EnumSet.of(StatutReservation.RESERVEE, StatutReservation.EN_COURS);

    private final ReservationRepository reservationRepository;
    private final VehiculeRepository vehiculeRepository;
    private final ClientRepository clientRepository;
    private final TarifService tarifService;
    private final EtatDesLieuxService etatDesLieuxService;
    private final ApplicationEventPublisher evenements;
    private final Clock clock;

    public ReservationService(ReservationRepository reservationRepository,
                              VehiculeRepository vehiculeRepository,
                              ClientRepository clientRepository,
                              TarifService tarifService,
                              EtatDesLieuxService etatDesLieuxService,
                              ApplicationEventPublisher evenements,
                              Clock clock) {
        this.reservationRepository = reservationRepository;
        this.vehiculeRepository = vehiculeRepository;
        this.clientRepository = clientRepository;
        this.tarifService = tarifService;
        this.etatDesLieuxService = etatDesLieuxService;
        this.evenements = evenements;
        this.clock = clock;
    }

    public List<Reservation> lister(StatutReservation statut) {
        return reservationRepository.rechercher(statut);
    }

    public Reservation obtenir(Long id) {
        return reservationRepository.findById(id)
                .orElseThrow(() -> new RessourceIntrouvableException("Réservation", id));
    }

    @Transactional
    public Reservation reserver(NouvelleReservation cmd) {
        verifierPeriode(cmd.dateDebut(), cmd.dateFin());
        if (cmd.dateDebut().isBefore(LocalDate.now(clock))) {
            throw new RegleMetierException("La date de début ne peut pas être dans le passé.");
        }
        Client client = clientRepository.findById(cmd.clientId())
                .orElseThrow(() -> new RessourceIntrouvableException("Client", cmd.clientId()));
        // Verrou sur le véhicule : deux réservations simultanées ne peuvent pas passer le contrôle ensemble.
        Vehicule vehicule = vehiculeRepository.findByIdPourMiseAJour(cmd.vehiculeId())
                .orElseThrow(() -> new RessourceIntrouvableException("Véhicule", cmd.vehiculeId()));

        if (vehicule.getStatut() == StatutVehicule.MAINTENANCE || vehicule.getStatut() == StatutVehicule.HORS_SERVICE) {
            throw new RegleMetierException("Le véhicule " + vehicule.getLibelle() + " est "
                    + vehicule.getStatut().getLibelle().toLowerCase() + ".");
        }
        boolean utilitaire = vehicule.getType() == TypeVehicule.UTILITAIRE;
        if (!tarifService.permisSuffisant(client.getDatePermis(), cmd.dateDebut(), utilitaire)) {
            throw new RegleMetierException("Le client doit avoir au moins "
                    + tarifService.anneesPermisRequises(utilitaire) + " an(s) de permis pour louer ce véhicule.");
        }
        if (reservationRepository.existeChevauchement(vehicule.getId(), cmd.dateDebut(), cmd.dateFin(), STATUTS_ACTIFS, null)) {
            throw new RegleMetierException("Le véhicule " + vehicule.getLibelle()
                    + " est déjà réservé sur tout ou partie de cette période.");
        }

        Reservation r = new Reservation();
        r.setReference("TMP-" + UUID.randomUUID().toString().substring(0, 12));
        r.setClient(client);
        r.setVehicule(vehicule);
        r.setDateDebut(cmd.dateDebut());
        r.setDateFin(cmd.dateFin());
        r.setTarifJournalier(vehicule.getTarifJournalier());
        r.setMontantPrevu(tarifService.montantPrevu(vehicule.getTarifJournalier(), cmd.dateDebut(), cmd.dateFin()));
        r.setCaution(vehicule.getCaution());
        r.setNotes(cmd.notes());
        r.setCreeLe(LocalDateTime.now(clock));
        r = reservationRepository.saveAndFlush(r);
        r.setReference("LOC-%d-%05d".formatted(r.getDateDebut().getYear(), r.getId()));
        evenements.publishEvent(new EvenementReservation(r.getId(), EvenementReservation.Type.CREEE));
        return r;
    }

    /** Remise des clés sans état des lieux détaillé (le kilométrage connu du véhicule est repris). */
    @Transactional
    public Reservation demarrer(Long id) {
        return demarrer(id, null, null);
    }

    /**
     * Remise des clés : la réservation devient un contrat en cours.
     *
     * @param edl     état des lieux de départ (facultatif)
     * @param auteur  email de la personne de l'agence qui le réalise
     */
    @Transactional
    public Reservation demarrer(Long id, EtatDesLieuxSaisi edl, String auteur) {
        Reservation r = obtenir(id);
        if (r.getStatut() != StatutReservation.RESERVEE) {
            throw new RegleMetierException("Seule une réservation au statut « Réservée » peut démarrer (statut actuel : "
                    + r.getStatut().getLibelle() + ").");
        }
        LocalDate aujourdhui = LocalDate.now(clock);
        if (aujourdhui.isAfter(r.getDateFin())) {
            throw new RegleMetierException("La période réservée est déjà terminée.");
        }
        Vehicule v = vehiculeRepository.findByIdPourMiseAJour(r.getVehicule().getId()).orElseThrow();
        if (v.getStatut() != StatutVehicule.DISPONIBLE) {
            throw new RegleMetierException("Le véhicule n'est pas disponible au départ (statut : "
                    + v.getStatut().getLibelle() + ").");
        }
        int kmDepart = v.getKilometrage();
        if (edl != null) {
            if (edl.kilometrage() < v.getKilometrage()) {
                throw new RegleMetierException("Le kilométrage relevé (" + edl.kilometrage()
                        + ") est inférieur au dernier kilométrage connu du véhicule (" + v.getKilometrage() + ").");
            }
            kmDepart = edl.kilometrage();
            etatDesLieuxService.enregistrer(r, MomentEtatDesLieux.DEPART, kmDepart, edl.carburant(), edl.proprete(),
                    edl.dommages(), edl.observations(), auteur);
            v.setKilometrage(kmDepart);
        }
        r.setStatut(StatutReservation.EN_COURS);
        r.setKmDepart(kmDepart);
        r.setDateDepart(LocalDateTime.now(clock));
        v.setStatut(StatutVehicule.LOUE);
        evenements.publishEvent(new EvenementReservation(r.getId(), EvenementReservation.Type.DEMARREE));
        return r;
    }

    @Transactional
    public Reservation cloturer(Long id, RetourVehicule cmd) {
        return cloturer(id, cmd, null);
    }

    /** Retour du véhicule : état des lieux de retour, calcul des frais et clôture du contrat. */
    @Transactional
    public Reservation cloturer(Long id, RetourVehicule cmd, String auteur) {
        Reservation r = obtenir(id);
        if (r.getStatut() != StatutReservation.EN_COURS) {
            throw new RegleMetierException("Seule une location en cours peut être clôturée.");
        }
        if (cmd.kmRetour() < r.getKmDepart()) {
            throw new RegleMetierException("Le kilométrage de retour (" + cmd.kmRetour()
                    + ") est inférieur au kilométrage de départ (" + r.getKmDepart() + ").");
        }
        LocalDate dateRetour = cmd.dateRetour() != null ? cmd.dateRetour() : LocalDate.now(clock);
        if (dateRetour.isBefore(r.getDateDebut())) {
            throw new RegleMetierException("La date de retour est antérieure au début de la location.");
        }

        int kmParcourus = cmd.kmRetour() - r.getKmDepart();
        r.setKmRetour(cmd.kmRetour());
        r.setDateRetourEffective(dateRetour);
        r.setFraisRetard(tarifService.fraisRetard(r.getTarifJournalier(), r.getDateFin(), dateRetour));
        r.setFraisKilometrage(tarifService.fraisKilometrage(kmParcourus, r.getDateDebut(), r.getDateFin(), dateRetour));
        r.setFraisDommages(cmd.fraisDommages() != null ? cmd.fraisDommages() : BigDecimal.ZERO);
        r.setEtatRetour(cmd.etatRetour());
        if (cmd.carburant() != null) {
            etatDesLieuxService.enregistrer(r, MomentEtatDesLieux.RETOUR, cmd.kmRetour(), cmd.carburant(), cmd.proprete(),
                    cmd.dommages(), cmd.etatRetour(), auteur);
            Integer carburantDepart = r.etatDesLieux(MomentEtatDesLieux.DEPART).map(EtatDesLieux::getCarburant).orElse(null);
            r.setFraisCarburant(etatDesLieuxService.fraisCarburant(carburantDepart, cmd.carburant()));
        }
        r.setStatut(StatutReservation.TERMINEE);

        Vehicule v = r.getVehicule();
        v.setKilometrage(cmd.kmRetour());
        v.setStatut(cmd.mettreEnMaintenance() ? StatutVehicule.MAINTENANCE : StatutVehicule.DISPONIBLE);
        evenements.publishEvent(new EvenementReservation(r.getId(), EvenementReservation.Type.CLOTUREE));
        return r;
    }

    @Transactional
    public Reservation annuler(Long id) {
        Reservation r = obtenir(id);
        if (r.getStatut() != StatutReservation.RESERVEE) {
            throw new RegleMetierException("Seule une réservation non démarrée peut être annulée.");
        }
        r.setStatut(StatutReservation.ANNULEE);
        evenements.publishEvent(new EvenementReservation(r.getId(), EvenementReservation.Type.ANNULEE));
        return r;
    }

    @Transactional
    public Paiement enregistrerPaiement(Long reservationId, NouveauPaiement cmd) {
        Reservation r = obtenir(reservationId);
        if (cmd.type() == TypePaiement.RETENUE_CAUTION) {
            throw new RegleMetierException("La retenue sur caution se fait en régularisant la pré-autorisation bancaire.");
        }
        if (r.getStatut() == StatutReservation.ANNULEE && cmd.type() != TypePaiement.RESTITUTION_CAUTION) {
            throw new RegleMetierException("Impossible d'encaisser sur une réservation annulée.");
        }
        if (cmd.type() == TypePaiement.RESTITUTION_CAUTION && cmd.montant().compareTo(r.getCautionDetenue()) > 0) {
            throw new RegleMetierException("La restitution dépasse la caution détenue (" + r.getCautionDetenue() + " €).");
        }
        if (cmd.type().regleLaLocation() && cmd.montant().compareTo(r.getResteAPayer()) > 0) {
            throw new RegleMetierException("Le montant dépasse le reste à payer (" + r.getResteAPayer() + " €).");
        }
        Paiement p = new Paiement();
        p.setMontant(cmd.montant());
        p.setMode(cmd.mode());
        p.setType(cmd.type());
        p.setCommentaire(cmd.commentaire());
        p.setDate(LocalDateTime.now(clock));
        r.ajouterPaiement(p);
        reservationRepository.flush();
        if (cmd.type().regleLaLocation()) {
            evenements.publishEvent(new EvenementReservation(r.getId(), EvenementReservation.Type.PAIEMENT_RECU, cmd.montant()));
        }
        return p;
    }

    public List<Reservation> historiqueClient(Long clientId) {
        return reservationRepository.findByClientIdOrderByDateDebutDesc(clientId);
    }

    public List<Reservation> historiqueVehicule(Long vehiculeId) {
        return reservationRepository.findByVehiculeIdOrderByDateDebutDesc(vehiculeId);
    }

    static void verifierPeriode(LocalDate debut, LocalDate fin) {
        if (debut == null || fin == null) {
            throw new RegleMetierException("Les dates de début et de fin sont obligatoires.");
        }
        if (fin.isBefore(debut)) {
            throw new RegleMetierException("La date de fin doit être postérieure ou égale à la date de début.");
        }
    }
}
