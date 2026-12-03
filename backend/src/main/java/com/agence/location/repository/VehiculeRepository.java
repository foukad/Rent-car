package com.agence.location.repository;

import com.agence.location.domain.StatutVehicule;
import com.agence.location.domain.TypeVehicule;
import com.agence.location.domain.Vehicule;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface VehiculeRepository extends JpaRepository<Vehicule, Long> {

    boolean existsByImmatriculationIgnoreCase(String immatriculation);

    boolean existsByImmatriculationIgnoreCaseAndIdNot(String immatriculation, Long id);

    long countByStatut(StatutVehicule statut);

    /** Verrou pessimiste : sérialise les réservations concurrentes sur un même véhicule. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select v from Vehicule v where v.id = :id")
    Optional<Vehicule> findByIdPourMiseAJour(@Param("id") Long id);

    List<Vehicule> findAllByOrderByMarqueAscModeleAsc();

    /**
     * Véhicules louables (ni maintenance ni hors service) sans réservation active
     * qui chevauche la période [debut, fin].
     */
    @Query("""
            select v from Vehicule v
            where v.statut in (com.agence.location.domain.StatutVehicule.DISPONIBLE,
                               com.agence.location.domain.StatutVehicule.LOUE)
              and (:type is null or v.type = :type)
              and not exists (
                  select r from Reservation r
                  where r.vehicule = v
                    and r.statut in (com.agence.location.domain.StatutReservation.RESERVEE,
                                     com.agence.location.domain.StatutReservation.EN_COURS)
                    and r.dateDebut <= :fin and r.dateFin >= :debut)
            order by v.tarifJournalier asc
            """)
    List<Vehicule> findDisponibles(@Param("debut") LocalDate debut,
                                   @Param("fin") LocalDate fin,
                                   @Param("type") TypeVehicule type);
}
