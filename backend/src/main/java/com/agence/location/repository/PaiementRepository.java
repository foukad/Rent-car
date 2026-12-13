package com.agence.location.repository;

import com.agence.location.domain.Paiement;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public interface PaiementRepository extends JpaRepository<Paiement, Long> {

    /** Chiffre d'affaires encaissé (acomptes, soldes et retenues sur caution) sur une période. */
    @Query("""
            select coalesce(sum(p.montant), 0) from Paiement p
            where p.type in (com.agence.location.domain.TypePaiement.ACOMPTE,
                             com.agence.location.domain.TypePaiement.SOLDE,
                             com.agence.location.domain.TypePaiement.RETENUE_CAUTION)
              and p.date >= :debut and p.date < :fin
            """)
    BigDecimal chiffreAffaires(@Param("debut") LocalDateTime debut, @Param("fin") LocalDateTime fin);
}
