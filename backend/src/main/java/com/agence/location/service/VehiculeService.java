package com.agence.location.service;

import com.agence.location.domain.StatutVehicule;
import com.agence.location.domain.TypeVehicule;
import com.agence.location.domain.Vehicule;
import com.agence.location.repository.ReservationRepository;
import com.agence.location.repository.VehiculeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class VehiculeService {

    private final VehiculeRepository vehiculeRepository;
    private final ReservationRepository reservationRepository;

    public VehiculeService(VehiculeRepository vehiculeRepository, ReservationRepository reservationRepository) {
        this.vehiculeRepository = vehiculeRepository;
        this.reservationRepository = reservationRepository;
    }

    public List<Vehicule> lister() {
        return vehiculeRepository.findAllByOrderByMarqueAscModeleAsc();
    }

    public Vehicule obtenir(Long id) {
        return vehiculeRepository.findById(id)
                .orElseThrow(() -> new RessourceIntrouvableException("Véhicule", id));
    }

    public List<Vehicule> disponibles(LocalDate debut, LocalDate fin, TypeVehicule type) {
        ReservationService.verifierPeriode(debut, fin);
        return vehiculeRepository.findDisponibles(debut, fin, type);
    }

    @Transactional
    public Vehicule creer(Vehicule vehicule) {
        vehicule.setId(null);
        vehicule.setImmatriculation(normaliser(vehicule.getImmatriculation()));
        if (vehiculeRepository.existsByImmatriculationIgnoreCase(vehicule.getImmatriculation())) {
            throw new RegleMetierException("Un véhicule immatriculé " + vehicule.getImmatriculation() + " existe déjà.");
        }
        if (vehicule.getStatut() == null || vehicule.getStatut() == StatutVehicule.LOUE) {
            vehicule.setStatut(StatutVehicule.DISPONIBLE);
        }
        return vehiculeRepository.save(vehicule);
    }

    @Transactional
    public Vehicule modifier(Long id, Vehicule donnees) {
        Vehicule v = obtenir(id);
        String immat = normaliser(donnees.getImmatriculation());
        if (vehiculeRepository.existsByImmatriculationIgnoreCaseAndIdNot(immat, id)) {
            throw new RegleMetierException("Un autre véhicule est déjà immatriculé " + immat + ".");
        }
        if (donnees.getKilometrage() < v.getKilometrage()) {
            throw new RegleMetierException("Le kilométrage ne peut pas diminuer (actuel : " + v.getKilometrage() + " km).");
        }
        // Le statut LOUE est piloté par les départs/retours, pas par la saisie manuelle.
        StatutVehicule statut = donnees.getStatut();
        if (v.getStatut() == StatutVehicule.LOUE) {
            statut = StatutVehicule.LOUE;
        } else if (statut == StatutVehicule.LOUE) {
            throw new RegleMetierException("Le statut « Loué » est attribué automatiquement au départ d'une location.");
        }
        v.setImmatriculation(immat);
        v.setMarque(donnees.getMarque());
        v.setModele(donnees.getModele());
        v.setType(donnees.getType());
        v.setCarburant(donnees.getCarburant());
        v.setPlaces(donnees.getPlaces());
        v.setVolumeM3(donnees.getVolumeM3());
        v.setKilometrage(donnees.getKilometrage());
        v.setTarifJournalier(donnees.getTarifJournalier());
        v.setCaution(donnees.getCaution());
        v.setStatut(statut);
        return v;
    }

    /** Supprime le véhicule s'il n'a aucun historique, sinon le passe hors service. */
    @Transactional
    public void supprimer(Long id) {
        Vehicule v = obtenir(id);
        if (v.getStatut() == StatutVehicule.LOUE) {
            throw new RegleMetierException("Impossible de retirer un véhicule actuellement loué.");
        }
        if (reservationRepository.existsByVehiculeId(id)) {
            v.setStatut(StatutVehicule.HORS_SERVICE);
        } else {
            vehiculeRepository.delete(v);
        }
    }

    private static String normaliser(String immatriculation) {
        return immatriculation == null ? null : immatriculation.trim().toUpperCase();
    }
}
