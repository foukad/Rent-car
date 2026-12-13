package com.agence.location.repository;

import com.agence.location.domain.Reservation;
import com.agence.location.domain.StatutReservation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public interface ReservationRepository extends JpaRepository<Reservation, Long> {

    @Query("""
            select count(r) > 0 from Reservation r
            where r.vehicule.id = :vehiculeId
              and r.statut in :statuts
              and r.dateDebut <= :fin and r.dateFin >= :debut
              and (:exclureId is null or r.id <> :exclureId)
            """)
    boolean existeChevauchement(@Param("vehiculeId") Long vehiculeId,
                                @Param("debut") LocalDate debut,
                                @Param("fin") LocalDate fin,
                                @Param("statuts") Collection<StatutReservation> statuts,
                                @Param("exclureId") Long exclureId);

    @Query("""
            select r from Reservation r join fetch r.client join fetch r.vehicule
            where (:statut is null or r.statut = :statut)
            order by r.dateDebut desc, r.id desc
            """)
    List<Reservation> rechercher(@Param("statut") StatutReservation statut);

    @Query("""
            select r from Reservation r join fetch r.client join fetch r.vehicule
            where r.statut = com.agence.location.domain.StatutReservation.RESERVEE
              and r.dateDebut = :jour
            order by r.id
            """)
    List<Reservation> departsDuJour(@Param("jour") LocalDate jour);

    @Query("""
            select r from Reservation r join fetch r.client join fetch r.vehicule
            where r.statut = com.agence.location.domain.StatutReservation.EN_COURS
              and r.dateFin <= :jour
            order by r.dateFin, r.id
            """)
    List<Reservation> retoursAttendus(@Param("jour") LocalDate jour);

    long countByStatut(StatutReservation statut);

    List<Reservation> findByClientIdOrderByDateDebutDesc(Long clientId);

    List<Reservation> findByVehiculeIdOrderByDateDebutDesc(Long vehiculeId);

    boolean existsByVehiculeId(Long vehiculeId);

    boolean existsByClientId(Long clientId);

    /** Réservations qui démarrent le jour donné et dont le client n'a pas encore reçu de rappel. */
    @Query("""
            select r from Reservation r join fetch r.client join fetch r.vehicule
            where r.statut = com.agence.location.domain.StatutReservation.RESERVEE
              and r.dateDebut = :jour and r.rappelEnvoye = false
            """)
    List<Reservation> aRappeler(@Param("jour") LocalDate jour);
}
