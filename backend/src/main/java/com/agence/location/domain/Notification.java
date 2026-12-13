package com.agence.location.domain;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * Notification affichée dans les applications. Destinataire : un client, ou l'agence
 * (tous les gestionnaires) quand {@code client} est vide.
 */
@Entity
@Table(name = "notification", indexes = {
        @Index(name = "idx_notification_client", columnList = "client_id, creeLe")
})
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    private Client client;

    @Column(nullable = false, length = 120)
    private String titre;

    @Column(nullable = false, length = 1000)
    private String message;

    private Long reservationId;

    @Column(nullable = false)
    private boolean lue;

    @Column(nullable = false)
    private LocalDateTime creeLe;

    public Long getId() { return id; }
    public Client getClient() { return client; }
    public void setClient(Client client) { this.client = client; }
    public String getTitre() { return titre; }
    public void setTitre(String titre) { this.titre = titre; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    public Long getReservationId() { return reservationId; }
    public void setReservationId(Long reservationId) { this.reservationId = reservationId; }
    public boolean isLue() { return lue; }
    public void setLue(boolean lue) { this.lue = lue; }
    public LocalDateTime getCreeLe() { return creeLe; }
    public void setCreeLe(LocalDateTime creeLe) { this.creeLe = creeLe; }
}
