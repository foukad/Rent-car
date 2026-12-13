package com.agence.location.repository;

import com.agence.location.domain.PieceJointe;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface PieceJointeRepository extends JpaRepository<PieceJointe, Long> {

    @Query("""
            select p from PieceJointe p join fetch p.etatDesLieux e join fetch e.reservation r join fetch r.client
            where p.id = :id
            """)
    Optional<PieceJointe> trouverAvecReservation(@Param("id") Long id);
}
