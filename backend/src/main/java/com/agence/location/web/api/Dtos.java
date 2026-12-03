package com.agence.location.web.api;

import com.agence.location.domain.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Représentations JSON exposées par l'API (les entités JPA ne sortent pas du serveur). */
public final class Dtos {

    private Dtos() {
    }

    public record VehiculeDto(Long id, String immatriculation, String marque, String modele, TypeVehicule type,
                              Carburant carburant, Integer places, BigDecimal volumeM3, Integer kilometrage,
                              BigDecimal tarifJournalier, BigDecimal caution, StatutVehicule statut) {
        public static VehiculeDto de(Vehicule v) {
            return new VehiculeDto(v.getId(), v.getImmatriculation(), v.getMarque(), v.getModele(), v.getType(),
                    v.getCarburant(), v.getPlaces(), v.getVolumeM3(), v.getKilometrage(),
                    v.getTarifJournalier(), v.getCaution(), v.getStatut());
        }
    }

    public record ClientDto(Long id, String nom, String prenom, String email, String telephone, String adresse,
                            String numeroPermis, LocalDate datePermis, LocalDate dateNaissance) {
        public static ClientDto de(Client c) {
            return new ClientDto(c.getId(), c.getNom(), c.getPrenom(), c.getEmail(), c.getTelephone(),
                    c.getAdresse(), c.getNumeroPermis(), c.getDatePermis(), c.getDateNaissance());
        }
    }

    public record PaiementDto(Long id, BigDecimal montant, ModePaiement mode, TypePaiement type,
                              LocalDateTime date, String commentaire) {
        public static PaiementDto de(Paiement p) {
            return new PaiementDto(p.getId(), p.getMontant(), p.getMode(), p.getType(), p.getDate(), p.getCommentaire());
        }
    }

    public record ReservationDto(Long id, String reference, StatutReservation statut,
                                 Long clientId, String client, Long vehiculeId, String vehicule,
                                 LocalDate dateDebut, LocalDate dateFin,
                                 BigDecimal tarifJournalier, BigDecimal montantPrevu, BigDecimal caution,
                                 Integer kmDepart, LocalDateTime dateDepart,
                                 Integer kmRetour, LocalDate dateRetourEffective, Integer kmParcourus,
                                 BigDecimal fraisRetard, BigDecimal fraisKilometrage, BigDecimal fraisDommages,
                                 BigDecimal montantTotal, BigDecimal montantRegle, BigDecimal resteAPayer,
                                 BigDecimal cautionDetenue, String etatRetour, String notes,
                                 List<PaiementDto> paiements) {
        public static ReservationDto de(Reservation r) {
            return new ReservationDto(r.getId(), r.getReference(), r.getStatut(),
                    r.getClient().getId(), r.getClient().getNomComplet(),
                    r.getVehicule().getId(), r.getVehicule().getLibelle(),
                    r.getDateDebut(), r.getDateFin(),
                    r.getTarifJournalier(), r.getMontantPrevu(), r.getCaution(),
                    r.getKmDepart(), r.getDateDepart(),
                    r.getKmRetour(), r.getDateRetourEffective(), r.getKmParcourus(),
                    r.getFraisRetard(), r.getFraisKilometrage(), r.getFraisDommages(),
                    r.getMontantTotal(), r.getMontantRegle(), r.getResteAPayer(),
                    r.getCautionDetenue(), r.getEtatRetour(), r.getNotes(),
                    r.getPaiements().stream().map(PaiementDto::de).toList());
        }
    }

    public record ReservationResumeDto(Long id, String reference, StatutReservation statut, String client,
                                       String vehicule, LocalDate dateDebut, LocalDate dateFin) {
        public static ReservationResumeDto de(Reservation r) {
            return new ReservationResumeDto(r.getId(), r.getReference(), r.getStatut(),
                    r.getClient().getNomComplet(), r.getVehicule().getLibelle(), r.getDateDebut(), r.getDateFin());
        }
    }

    public record TableauDeBordDto(long vehiculesTotal, long vehiculesDisponibles, long vehiculesLoues,
                                   long vehiculesMaintenance, long locationsEnCours, long reservationsAVenir,
                                   BigDecimal chiffreAffairesMois, int tauxOccupation,
                                   List<ReservationResumeDto> departsDuJour,
                                   List<ReservationResumeDto> retoursAttendus) {
    }
}
