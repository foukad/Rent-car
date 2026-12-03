package com.agence.location.repository;

import com.agence.location.domain.Client;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ClientRepository extends JpaRepository<Client, Long> {

    boolean existsByEmailIgnoreCase(String email);

    java.util.Optional<Client> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCaseAndIdNot(String email, Long id);

    boolean existsByNumeroPermisIgnoreCase(String numeroPermis);

    boolean existsByNumeroPermisIgnoreCaseAndIdNot(String numeroPermis, Long id);

    @Query("""
            select c from Client c
            where :q is null or :q = ''
               or lower(c.nom) like lower(concat('%', :q, '%'))
               or lower(c.prenom) like lower(concat('%', :q, '%'))
               or lower(c.email) like lower(concat('%', :q, '%'))
               or lower(c.numeroPermis) like lower(concat('%', :q, '%'))
            order by c.nom, c.prenom
            """)
    List<Client> rechercher(@Param("q") String q);
}
