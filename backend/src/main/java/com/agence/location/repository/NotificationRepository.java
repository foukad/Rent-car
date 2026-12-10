package com.agence.location.repository;

import com.agence.location.domain.Notification;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    List<Notification> findByClientIdOrderByCreeLeDescIdDesc(Long clientId, Limit limit);

    List<Notification> findByClientIsNullOrderByCreeLeDescIdDesc(Limit limit);

    long countByClientIdAndLueFalse(Long clientId);

    long countByClientIsNullAndLueFalse();

    @Modifying
    @Query("update Notification n set n.lue = true where n.client.id = :clientId and n.lue = false")
    int marquerToutesLuesClient(@Param("clientId") Long clientId);

    @Modifying
    @Query("update Notification n set n.lue = true where n.client is null and n.lue = false")
    int marquerToutesLuesAgence();
}
