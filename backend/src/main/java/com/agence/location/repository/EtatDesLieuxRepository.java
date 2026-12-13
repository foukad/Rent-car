package com.agence.location.repository;

import com.agence.location.domain.EtatDesLieux;
import com.agence.location.domain.MomentEtatDesLieux;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface EtatDesLieuxRepository extends JpaRepository<EtatDesLieux, Long> {

    Optional<EtatDesLieux> findByReservationIdAndMoment(Long reservationId, MomentEtatDesLieux moment);
}
