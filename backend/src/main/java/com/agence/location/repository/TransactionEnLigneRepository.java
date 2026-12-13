package com.agence.location.repository;

import com.agence.location.domain.TransactionEnLigne;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;
import java.util.Optional;

public interface TransactionEnLigneRepository extends JpaRepository<TransactionEnLigne, Long> {

    /** Verrou : un webhook et une actualisation manuelle ne doivent pas comptabiliser deux fois le même paiement. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from TransactionEnLigne t where t.id = :id")
    Optional<TransactionEnLigne> findByIdPourMiseAJour(@Param("id") Long id);

    Optional<TransactionEnLigne> findByReferenceExterne(String referenceExterne);

    Optional<TransactionEnLigne> findFirstByIntentionId(String intentionId);
}
