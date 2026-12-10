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
                                 List<PaiementDto> paiements,
                                 BigDecimal fraisCarburant,
                                 StatutTransaction statutCaution, BigDecimal cautionPreautorisee,
                                 BigDecimal retenueCautionProposee,
                                 List<EtatDesLieuxDto> etatsDesLieux,
                                 List<TransactionDto> transactions) {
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
                    r.getPaiements().stream().map(PaiementDto::de).toList(),
                    r.getFraisCarburant(),
                    r.getCautionEnLigne().map(TransactionEnLigne::getStatut).orElse(null),
                    r.getCautionPreautorisee(), r.getRetenueCautionProposee(),
                    r.getEtatsDesLieux().stream().map(EtatDesLieuxDto::de).toList(),
                    r.getTransactions().stream().map(TransactionDto::de).toList());
        }
    }

    public record DommageDto(String zone, String description, GraviteDommage gravite, boolean nouveau) {
        public static DommageDto de(Dommage d) {
            return new DommageDto(d.getZone(), d.getDescription(), d.getGravite(), d.isNouveau());
        }
    }

    public record PieceJointeDto(Long id, TypePieceJointe type, String nom, String typeContenu, long taille,
                                 LocalDateTime ajouteLe) {
        public static PieceJointeDto de(PieceJointe p) {
            return new PieceJointeDto(p.getId(), p.getType(), p.getNomOrigine(), p.getTypeContenu(), p.getTaille(),
                    p.getAjouteLe());
        }
    }

    /** @param carburant jauge en huitièmes (0 = vide, 8 = plein) */
    public record EtatDesLieuxDto(Long id, MomentEtatDesLieux moment, Integer kilometrage, Integer carburant,
                                  Proprete proprete, List<DommageDto> dommages, String observations,
                                  LocalDateTime realiseLe, String realisePar,
                                  PieceJointeDto pv, List<PieceJointeDto> photos) {
        public static EtatDesLieuxDto de(EtatDesLieux e) {
            return new EtatDesLieuxDto(e.getId(), e.getMoment(), e.getKilometrage(), e.getCarburant(),
                    e.getProprete(), e.getDommages().stream().map(DommageDto::de).toList(), e.getObservations(),
                    e.getRealiseLe(), e.getRealisePar(),
                    e.getPv().map(PieceJointeDto::de).orElse(null),
                    e.getPhotos().stream().map(PieceJointeDto::de).toList());
        }
    }

    /** @param urlPaiement page de paiement à ouvrir dans le navigateur ; vide si rien à faire côté client */
    public record TransactionDto(Long id, NatureTransaction nature, StatutTransaction statut, BigDecimal montant,
                                 BigDecimal montantCapture, String prestataire, String urlPaiement, String message,
                                 LocalDateTime creeLe, LocalDateTime majLe) {
        public static TransactionDto de(TransactionEnLigne t) {
            String url = t.getStatut() == StatutTransaction.EN_ATTENTE ? t.getUrlPaiement() : null;
            return new TransactionDto(t.getId(), t.getNature(), t.getStatut(), t.getMontant(), t.getMontantCapture(),
                    t.getPrestataire(), url, t.getMessage(), t.getCreeLe(), t.getMajLe());
        }
    }

    public record NotificationDto(Long id, String titre, String message, Long reservationId, boolean lue,
                                  LocalDateTime creeLe) {
        public static NotificationDto de(Notification n) {
            return new NotificationDto(n.getId(), n.getTitre(), n.getMessage(), n.getReservationId(), n.isLue(),
                    n.getCreeLe());
        }
    }

    public record LienDto(String url, LocalDateTime expireLe) {
    }

    public record CompteurDto(long nonLues) {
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
